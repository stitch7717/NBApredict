"""NBA 预测系统后端 —— 业务级并发压测场景

目标：http://127.0.0.1:8080 （context-path=/api，接口无强制鉴权）
依赖：httpx；同目录 loadkit.py
DB 断言：直连 MySQL（nba_predict），压完查库验证业务语义

运行：
  python scripts/scenario_loadtest.py --baseline-only   # 先跑基线
  python scripts/scenario_loadtest.py                   # 全套（含 120s 浸泡）
"""

import argparse
import os
import asyncio
import json
import re
import subprocess
import time
from datetime import datetime

import httpx

from loadkit import rand_name, report, soak, spike, timed

# ==================== 目标与接口 ====================

BASE = "http://127.0.0.1:8080"
API = "/api"
REGISTER = f"{API}/auth/register"
LOGIN = f"{API}/auth/login"
READ_LIST = f"{API}/team/list"
READ_GAME = f"{API}/game/detail"          # 走 Redis 缓存的详情读
WRITE_REGISTER = REGISTER                 # 有唯一约束的写（sys_user.uk_username）
ENTRY = f"{API}/v3/api-docs"              # 入口层（OpenAPI 文档）
TASK_TRIGGER = f"{API}/task/trigger"      # Quartz 手动触发
TASK_NAME = "update_matchup_data"         # 幂等校验用任务（算法服务不可用时会快速失败）

MYSQL = r"C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe"
DB = "nba_predict"
DB_USER = "root"
DB_PWD = os.getenv("DB_PASSWORD", "")

if not DB_PWD:
    raise SystemExit("请先设置环境变量 DB_PASSWORD（脚本不再内置默认密码）")

PREFIX = "lt"  # 压测账号统一前缀，便于事后清理


# ==================== DB 断言工具 ====================

def sql(query: str) -> str:
    """执行 SQL，返回 -N -B 模式的纯文本结果。"""
    out = subprocess.run(
        [MYSQL, f"-u{DB_USER}", f"-p{DB_PWD}", "-D", DB, "-N", "-B", "-e", query],
        capture_output=True, text=True, timeout=60,
    )
    if out.returncode != 0:
        raise RuntimeError(f"SQL 失败: {out.stderr.strip()[:200]}")
    return out.stdout.strip()


def count_users(username: str) -> int:
    return int(sql(f"select count(*) from sys_user where username='{username}'") or 0)


def count_users_prefix(prefix: str) -> int:
    return int(sql(f"select count(*) from sys_user where username like '{prefix}\\_%'") or 0)


# ==================== 进程内存采样（Windows，无 docker） ====================

def find_pid_by_port(port: int) -> int | None:
    out = subprocess.run(["netstat", "-ano"], capture_output=True, text=True, timeout=30).stdout
    for line in out.splitlines():
        if f":{port}" in line and "LISTENING" in line:
            m = re.search(r"(\d+)\s*$", line.strip())
            if m:
                return int(m.group(1))
    return None


def proc_mem_mb(pid: int) -> float | None:
    out = subprocess.run(
        ["tasklist", "/FI", f"PID eq {pid}", "/FO", "CSV", "/NH"],
        capture_output=True, text=True, timeout=30,
    ).stdout.strip()
    if not out or "No tasks" in out:
        return None
    try:
        fields = [f.strip('"') for f in out.splitlines()[0].split('","')]
        mem = fields[-1].replace('"', '').replace(" K", "").replace(",", "")
        return round(int(mem) / 1024, 1)
    except Exception:
        return None


# ==================== 鉴权 ====================

async def register(c: httpx.AsyncClient, username: str, password="pass123456") -> httpx.Response:
    return await c.post(REGISTER, json={"username": username, "password": password})


async def auth_header(c: httpx.AsyncClient) -> dict:
    """注册 + 登录拿 token（接口本身不强制鉴权，token 仅用于模拟真实身份）。"""
    u = rand_name(PREFIX)
    await register(c, u)
    r = await c.post(LOGIN, json={"username": u, "password": "pass123456"})
    token = ""
    try:
        token = r.json().get("data", {}).get("token") or ""
    except Exception:
        pass
    return {"Authorization": f"Bearer {token}"} if token else {}


async def pick_game_id(c: httpx.AsyncClient) -> int:
    r = await c.get(f"{API}/game/list", params={"page": 1, "size": 1})
    recs = r.json().get("data", {}).get("records", [])
    return recs[0]["gameId"] if recs else 1


# ==================== 基线四件套 ====================

async def baseline(c: httpx.AsyncClient) -> list:
    H = await auth_header(c)
    gid = await pick_game_id(c)
    results = []

    async def entry(i):
        return (await c.get(ENTRY)).status_code
    results.append(await timed("基线-入口(OpenAPI)", entry, 200, 50))

    async def read_list(i):
        return (await c.get(READ_LIST, params={"page": 1, "size": 20}, headers=H)).status_code
    results.append(await timed("基线-读-球队列表", read_list, 200, 50))

    async def read_detail(i):
        return (await c.get(f"{READ_GAME}/{gid}", headers=H)).status_code
    results.append(await timed("基线-读-赛事详情(缓存路径)", read_detail, 200, 50))

    async def write(i):
        r = await register(c, rand_name(PREFIX))
        return r.status_code
    results.append(await timed("基线-写-用户注册(BCrypt+唯一索引)", write, 100, 50))

    async def flow(i):
        h = await auth_header(c)                       # 每个虚拟用户独立身份
        r1 = (await c.get(READ_LIST, params={"page": 1, "size": 10}, headers=h)).status_code
        r2 = (await c.get(f"{READ_GAME}/{gid}", headers=h)).status_code
        return r1 if r1 >= 400 else r2
    results.append(await timed("基线-多用户完整流程", flow, 10, 10))
    return results


# ==================== 业务级四件套 ====================

async def business_level(c: httpx.AsyncClient) -> list:
    H = await auth_header(c)
    gid = await pick_game_id(c)
    results = []

    # --- 1. 尖峰：瞬时 300 并发打缓存读 ---
    async def spike_req(i):
        return (await c.get(f"{READ_GAME}/{gid}", headers=H)).status_code
    results.append(await spike("尖峰-瞬时300并发读", spike_req, 300))

    # --- 2. 一致性A：唯一性资源（同一用户名 50 并发注册）---
    same_user = rand_name(PREFIX) + "_same"
    stat = {"created": 0, "exists": 0, "other": 0}

    async def dup_register(i):
        r = await register(c, same_user)
        try:
            code = r.json().get("code")
        except Exception:
            code = None
        if code == 200:
            stat["created"] += 1
        elif code == 1009:
            stat["exists"] += 1
        else:
            stat["other"] += 1
        return r.status_code

    def assert_unique(r):
        rows = count_users(same_user)
        if rows != 1:
            r.errors.append(f"唯一性FAIL: 库中 {rows} 行（期望 1）")
        if stat["created"] != 1:
            r.errors.append(f"唯一性FAIL: 成功创建 {stat['created']} 次（期望 1）")
        if r.errors and stat["other"]:
            r.errors.append(f"异常响应 {stat['other']} 次（唯一约束冲突未被捕获→500）")

    results.append(await timed("一致性-并发注册同一用户名", dup_register, 50, 50,
                               on_result=assert_unique))

    # --- 3. 一致性B：并发写入无丢失（50 个不同用户名）---
    before = count_users_prefix(PREFIX)
    n_diff = 50

    async def diff_register(i):
        r = await register(c, rand_name(PREFIX))
        return r.status_code

    def assert_no_lost(r):
        after = count_users_prefix(PREFIX)
        delta = after - before
        if delta != n_diff:
            r.errors.append(f"丢失写入: 期望 +{n_diff}，实际 +{delta}")

    results.append(await timed("一致性-并发注册不同用户名(无丢失)", diff_register, n_diff, 50,
                               on_result=assert_no_lost))

    # --- 4. 一致性C：Quartz 手动触发幂等（并发触发同一任务，只允许一个执行体）---
    window_start = datetime.now().strftime("%Y-%m-%d %H:%M:%S")

    async def trigger(i):
        return (await c.post(f"{TASK_TRIGGER}/{TASK_NAME}")).status_code

    def assert_task_idempotent(r):
        # 等任务收尾，再查执行日志
        time.sleep(6)
        rows = sql(
            "select execute_status, ifnull(execute_time,''), ifnull(finish_time,'') "
            f"from schedule_task_log where task_name='{TASK_NAME}' "
            f"and execute_time >= '{window_start}' order by log_id"
        )
        executed, skipped, running = [], 0, 0
        for line in rows.splitlines():
            parts = line.split("\t")
            if len(parts) < 3:
                continue
            status, st, ft = parts[0], parts[1], parts[2]
            if status == "SKIPPED":
                skipped += 1
            elif not ft:
                running += 1
                executed.append((st, st))
            else:
                executed.append((st, ft))
        # 执行区间重叠检测：排序后相邻区间若 start < 前一个 finish 视为并发重叠
        executed.sort()
        overlap = 0
        for i in range(1, len(executed)):
            if executed[i][0] < executed[i - 1][1]:
                overlap += 1
        if not executed:
            r.errors.append("幂等FAIL: 没有任何一次真正执行")
        if overlap:
            r.errors.append(f"幂等FAIL: 出现 {overlap} 次执行区间重叠（同一任务并发执行）")
        r.extra["task_executed"] = len(executed)
        r.extra["task_skipped"] = skipped
        r.extra["task_running"] = running
        r.extra["task_overlap"] = overlap
        print(f"  [Quartz 幂等] 实际执行={len(executed)} 跳过={skipped} "
              f"未结束={running} 重叠={overlap}")

    results.append(await timed("一致性-Quartz并发触发同一任务", trigger, 20, 20,
                               on_result=assert_task_idempotent))

    # --- 5. 浸泡：120s 持续混合负载 + JVM 内存采样 ---
    pid = find_pid_by_port(8080)
    mem_samples = []

    async def soak_req(i):
        if i % 10 < 7:
            return (await c.get(READ_LIST, params={"page": 1, "size": 20}, headers=H)).status_code
        if i % 10 < 9:
            return (await c.get(f"{READ_GAME}/{gid}", headers=H)).status_code
        return (await register(c, rand_name(PREFIX))).status_code

    async def mem_sampler():
        while True:
            await asyncio.sleep(15)
            m = proc_mem_mb(pid) if pid else None
            if m:
                mem_samples.append(m)

    sampler = asyncio.create_task(mem_sampler())
    r = await soak("浸泡-持续混合负载", soak_req, seconds=120, qps=15, mem_container=None)
    sampler.cancel()
    if len(mem_samples) >= 2:
        growth = round(mem_samples[-1] - mem_samples[0], 1)
        r.extra["mem_first_mb"] = mem_samples[0]
        r.extra["mem_last_mb"] = mem_samples[-1]
        r.extra["mem_growth_mb"] = growth
        r.extra["leak"] = growth >= 100
        print(f"  [JVM 内存] {mem_samples[0]}MB → {mem_samples[-1]}MB（增长 {growth}MB）"
              f" 采样点={len(mem_samples)}")
    else:
        print(f"  [JVM 内存] 采样不足（pid={pid}, samples={mem_samples}）")
    results.append(r)
    return results


async def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--base", default=BASE)
    ap.add_argument("--skip-soak", action="store_true")
    ap.add_argument("--baseline-only", action="store_true")
    args = ap.parse_args()

    async with httpx.AsyncClient(base_url=args.base.rstrip("/"), timeout=60,
                                 trust_env=False) as c:
        results = await baseline(c)
        if not args.baseline_only:
            results += await business_level(c)
    ok = report(results)
    print("\n压测产生账号前缀:", PREFIX, "（可执行 cleanup.sql 清理）")
    raise SystemExit(0 if ok else 1)


if __name__ == "__main__":
    asyncio.run(main())
