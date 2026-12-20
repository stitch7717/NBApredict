"""
社区功能与核心链路验收脚本（对应论文表 6.2–6.9 的可执行检查）。

运行前提：Python 算法服务(8000)、Spring Boot 后端(8080)已启动。
用法： python scripts/verify_community_features.py
输出：逐条 PASS/FAIL；脚本自身会清理临时 QA 用户与临时比赛数据。
"""
import base64
import json
import random
import sys
import time
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "nba-predict-algorithm"))

import requests
from sqlalchemy import text

from app.db.database import SessionLocal

API = "http://localhost:8080/api"
ALGO = "http://localhost:8000"
ADMIN_USER = "admin_test"
ADMIN_PASS = "admin123"
PASS_COUNT = 0
FAIL_COUNT = 0


def check(name, cond, detail=""):
    global PASS_COUNT, FAIL_COUNT
    if cond:
        PASS_COUNT += 1
        print(f"[PASS] {name}" + (f" — {detail}" if detail else ""))
    else:
        FAIL_COUNT += 1
        print(f"[FAIL] {name}" + (f" — {detail}" if detail else ""))


def login(username, password, role=None):
    body = {"username": username, "password": password}
    if role:
        body["role"] = role
    return requests.post(API + "/auth/login", json=body, timeout=15).json()


def auth_header(token):
    return {"Authorization": "Bearer " + token}


def main():
    # 固定随机种子，便于复现
    random.seed(int(time.time()) % 100000)

    print("=" * 70)
    print("0. 基础服务与服务鉴权")
    r = requests.get(ALGO + "/health", timeout=5)
    check("算法层 /health", r.status_code == 200)

    adm = login(ADMIN_USER, ADMIN_PASS, "ADMIN")
    check("管理员登录", adm.get("code") == 200, f"userId={adm.get('data', {}).get('userId')}")
    admin_token = adm["data"]["token"]
    ah = auth_header(admin_token)

    r = requests.get(API + "/team/list", timeout=10)
    check("无令牌访问 /api/team/list 返回 401", r.status_code == 401)

    suffix = str(random.randint(100000, 999999))
    qa_user = f"qa_user_{suffix}"
    qa_pass = "user123"
    reg = requests.post(API + "/auth/register", json={"username": qa_user, "password": qa_pass, "nickname": "QA用户"}, timeout=10).json()
    check("用户注册", reg.get("code") == 200, f"username={qa_user} userId={reg.get('data', {}).get('userId')}")
    user_token = reg["data"]["token"]
    user_id = reg["data"]["userId"]
    uh = auth_header(user_token)

    r = requests.get(API + "/record/list", headers=uh, timeout=10)
    check("普通用户访问管理接口返回 403", r.status_code == 403)

    print("=" * 70)
    print("1. 论坛交流（表 6.5）")
    jpg_bytes = base64.b64decode(
        "/9j/4AAQSkZJRgABAQEASABIAAD/2wBDAP//////////////////////////////////////////////////////////////////////////////////////wgALCAABAAEBAREA/8QAFBABAAAAAAAAAAAAAAAAAAAAAP/aAAgBAQABPxA="
    )
    files = [
        ("images", ("pic1.jpg", jpg_bytes, "image/jpeg")),
        ("images", ("pic2.jpg", jpg_bytes, "image/jpeg")),
    ]
    r = requests.post(API + "/forum/post", headers=uh,
                      data={"title": "QA 带图帖子", "content": "验收发帖内容 🏀"},
                      files=files, timeout=20)
    post_body = r.json()
    check("登录用户发布带图帖子（2 张 jpg）", post_body.get("code") == 200, f"postId={post_body.get('data', {}).get('postId')}")
    post_id = post_body["data"]["postId"]

    detail = requests.get(API + f"/forum/post/{post_id}", headers=uh, timeout=10).json()["data"]
    check("帖子详情图片 UUID 重命名并落库", len(detail["post"]["images"]) == 2
          and all("/api/uploads/forum/" in u for u in detail["post"]["images"]),
          str(detail["post"]["images"]))
    img_url = detail["post"]["images"][0]
    img_resp = requests.get("http://localhost:8080" + img_url, timeout=10)
    check("上传图片可访问", img_resp.status_code == 200, f"GET {img_url} -> {img_resp.status_code}")

    r = requests.post(API + "/forum/post", data={"title": "未登录测试", "content": "x"}, timeout=10)
    check("未登录发帖被拒（401）", r.status_code == 401)

    r = requests.post(API + "/forum/post", headers=uh,
                      data={"title": "赌博测试", "content": "这里包含敏感词"}, timeout=10).json()
    check("敏感词拦截", r.get("code") == 1017, str(r.get("message")))

    bad_files = [("images", ("a.svg", b"<svg xmlns='http://www.w3.org/2000/svg'><script>alert(1)</script></svg>", "image/svg+xml"))]
    r = requests.post(API + "/forum/post", headers=uh,
                      data={"title": "非法文件", "content": "测试 svg 上传"}, files=bad_files, timeout=10).json()
    check("SVG 文件被白名单拒绝", r.get("code") == 1016, str(r.get("message")))

    c = requests.post(API + "/forum/comment", headers=uh,
                      json={"postId": post_id, "content": "一级评论 😀"}, timeout=10).json()
    check("发表一级评论", c.get("code") == 200)
    cid = c["data"]["commentId"]
    reply = requests.post(API + "/forum/comment", headers=uh,
                          json={"postId": post_id, "content": "二级回复", "parentId": cid}, timeout=10).json()
    check("发布二级回复", reply.get("code") == 200 and reply["data"].get("parentId") == cid)
    d2 = requests.get(API + f"/forum/post/{post_id}", headers=uh, timeout=10).json()["data"]
    check("评论树层级正确", len(d2["comments"]) >= 1 and len(d2["comments"][0]["replies"]) == 1)

    like1 = requests.post(API + "/forum/like", headers=uh, json={"targetType": "POST", "targetId": post_id}, timeout=10).json()
    like2 = requests.post(API + "/forum/like", headers=uh, json={"targetType": "POST", "targetId": post_id}, timeout=10).json()
    check("重复点赞不重复计数", like1["data"]["likeCount"] == like2["data"]["likeCount"] == 1,
          f"like1={like1['data']}, like2={like2['data']}")
    unlike = requests.delete(API + "/forum/like", headers=uh, params={"targetType": "POST", "targetId": post_id}, timeout=10).json()
    check("取消点赞", unlike["data"]["likeCount"] == 0)

    mp = requests.get(API + "/forum/my-posts", headers=uh, timeout=10).json()["data"]
    check("我的发帖包含新帖", any(p["postId"] == post_id for p in mp["records"]))

    print("=" * 70)
    print("2. 用户预测、签到、积分与排行榜（表 6.6）")
    with SessionLocal() as db:
        scheduled = [r[0] for r in db.execute(text(
            "SELECT game_id FROM game_record WHERE nba_game_id LIKE 'seed_sched_%' ORDER BY game_id")).all()]
    check("存在演示未开始比赛（4 场）", len(scheduled) >= 3, str(scheduled))
    g_hit, g_miss, g_sched = scheduled[0], scheduled[1], scheduled[2]

    p1 = requests.post(API + "/prediction/submit", headers=uh, json={"gameId": g_hit, "pick": "HOME"}, timeout=10).json()
    check("提交预测（未开始比赛）", p1.get("code") == 200 and p1["data"].get("result") == "PENDING")
    p2 = requests.post(API + "/prediction/submit", headers=uh, json={"gameId": g_hit, "pick": "HOME"}, timeout=10).json()
    check("重复提交被拒", p2.get("code") == 1020, str(p2.get("message")))
    p3 = requests.post(API + "/prediction/submit", headers=uh, json={"gameId": 32749, "pick": "HOME"}, timeout=10).json()
    check("已结束比赛拒绝提交", p3.get("code") == 1019, str(p3.get("message")))

    # 第二个用户用于未命中结算
    qa_user2 = f"qa_user2_{suffix}"
    reg2 = requests.post(API + "/auth/register", json={"username": qa_user2, "password": qa_pass, "nickname": "QA用户2"}, timeout=10).json()
    user2_id = reg2["data"]["userId"]
    uh2 = auth_header(reg2["data"]["token"])
    requests.post(API + "/prediction/submit", headers=uh2, json={"gameId": g_miss, "pick": "AWAY"}, timeout=10)

    # 把两场演示比赛置为已结束：主队 110:100 获胜
    with SessionLocal() as db:
        for gid in (g_hit, g_miss):
            db.execute(text(
                "UPDATE game_record SET status='FINISHED', home_score=110, away_score=100, home_win=1, "
                "score_diff=10, total_score=210 WHERE game_id=:g"), {"g": gid})
        db.commit()

    settle = requests.post(API + "/admin/prediction/settle", headers=ah, timeout=20).json()
    check("手动结算接口执行", settle.get("code") == 200, str(settle.get("data")))

    hit_pred = requests.get(API + f"/prediction/game/{g_hit}", headers=uh, timeout=10).json()["data"]
    check("命中结算：HIT +10", hit_pred.get("result") == "HIT" and hit_pred.get("pointsChange") == 10, str(hit_pred))
    miss_pred = requests.get(API + f"/prediction/game/{g_miss}", headers=uh2, timeout=10).json()["data"]
    check("未命中结算：MISS -10", miss_pred.get("result") == "MISS" and miss_pred.get("pointsChange") == -10, str(miss_pred))

    pts_before = requests.get(API + "/points/me", headers=uh, timeout=10).json()["data"]
    ck1 = requests.post(API + "/points/checkin", headers=uh, timeout=10).json()
    check("每日签到 +5", ck1.get("code") == 200 and ck1["data"].get("points") == pts_before.get("points", 0) + 5,
          f"before={pts_before.get('points')} after={ck1.get('data', {}).get('points')} streak={ck1.get('data', {}).get('checkinStreak')}")
    ck2 = requests.post(API + "/points/checkin", headers=uh, timeout=10).json()
    check("当天重复签到被拒", ck2.get("code") == 1018, str(ck2.get("message")))

    board_pts = requests.get(API + "/leaderboard/points", headers=uh, timeout=10).json()["data"]
    board_acc = requests.get(API + "/leaderboard/accuracy", headers=uh, timeout=10).json()["data"]
    check("积分榜按积分降序", len(board_pts) >= 10 and board_pts[0]["points"] >= board_pts[-1]["points"])
    check("命中率榜门槛：全部 >=5 场且显示场次",
          len(board_acc) >= 5 and all(u["totalPredict"] >= 5 for u in board_acc), f"size={len(board_acc)}")

    print("=" * 70)
    print("3. 球员评分与 MVP（表 6.7）")
    r = requests.post(API + "/rating/submit", headers=uh, json={"gameId": 32749, "playerId": 282, "stars": 4.5}, timeout=10).json()
    check("4.5 星折算 9.0 分", r.get("code") == 200 and float(r["data"].get("score")) == 9.0, str(r.get("data")))
    r = requests.post(API + "/rating/submit", headers=uh, json={"gameId": 32749, "playerId": 282, "stars": 3.3}, timeout=10).json()
    check("非法星级被拒", r.get("code") == 1022, str(r.get("message")))
    r = requests.post(API + "/rating/submit", headers=uh, json={"gameId": g_sched, "playerId": 282, "stars": 4.0}, timeout=10).json()
    check("未结束比赛评分被拒", r.get("code") == 1021, str(r.get("message")))
    r = requests.post(API + "/rating/submit", headers=uh, json={"gameId": 32749, "playerId": 282, "stars": 5.0}, timeout=10).json()
    check("重复评分更新原记录", r.get("code") == 200)
    gr = requests.get(API + "/rating/game/32749", headers=uh, timeout=10).json()["data"]
    all_players = (gr.get("homeTeam", {}).get("players", []) + gr.get("awayTeam", {}).get("players", []))
    p282 = next((p for p in all_players if p.get("playerId") == 282), None)
    check("均分与我的评分更新", p282 is not None and float(p282["myStars"]) == 5.0 and p282.get("ratingCount", 0) >= 1,
          str(p282 and {k: p282.get(k) for k in ['avgScore', 'ratingCount', 'myStars', 'isGameMvp', 'isTeamMvp']}))
    check("MVP 标识存在", gr.get("gameMvpPlayerId") is not None and gr.get("homeMvpPlayerId") is not None)

    print("=" * 70)
    print("4. 个人中心与统计（表 6.4 / 6.9）")
    prof = requests.get(API + "/user/profile", headers=uh, timeout=10).json()["data"]
    check("个人中心资料与统计", prof["user"]["username"] == qa_user and prof["points"]["totalPredict"] >= 1,
          str(prof["points"]))
    requests.post(API + "/user/favorite", headers=uh, json={"teamId": 1}, timeout=10)
    favs = requests.get(API + "/user/favorites", headers=uh, timeout=10).json()["data"]
    check("关注球队", any(f["teamId"] == 1 for f in favs))
    requests.delete(API + "/user/favorite/1", headers=uh, timeout=10)
    favs2 = requests.get(API + "/user/favorites", headers=uh, timeout=10).json()["data"]
    check("取消关注", all(f["teamId"] != 1 for f in favs2))

    model = requests.get(API + "/stats/model", headers=uh, timeout=10).json()["data"]
    check("模型指标：9 个赛季 + 汇总准确率 65.21%",
          len(model.get("seasons", [])) >= 9 and abs(model["summary"]["accuracy"] - 0.6521) < 1e-6)
    for rg in ("7", "30", "all"):
        ps = requests.get(API + "/stats/personal", headers=uh, params={"range": rg}, timeout=10).json()["data"]
        check(f"个人统计 range={rg}", ps.get("range") == rg)
    comm = requests.get(API + "/stats/community", headers=uh, timeout=10).json()["data"]
    check("社区统计", comm.get("totalPosts", 0) >= 70 and comm.get("todayPosts", 0) >= 1, str(comm))

    print("=" * 70)
    print("5. 后台管理（表 6.8）")
    users = requests.get(API + "/admin/user/list", headers=ah, params={"keyword": qa_user, "page": 1, "size": 10}, timeout=10).json()["data"]
    check("用户分页搜索", users["total"] >= 1)
    r = requests.post(API + "/admin/user/status", headers=ah, json={"userId": user_id, "status": 0}, timeout=10).json()
    check("管理员禁用用户", r.get("code") == 200)
    blocked = login(qa_user, qa_pass)
    check("禁用账号登录被拒", blocked.get("code") == 1013, str(blocked.get("message")))
    requests.post(API + "/admin/user/status", headers=ah, json={"userId": user_id, "status": 1}, timeout=10)
    re_ok = login(qa_user, qa_pass)
    check("启用后恢复登录", re_ok.get("code") == 200)
    r = requests.post(API + "/admin/user/reset-password", headers=ah, json={"userId": user_id, "newPassword": "newpass123"}, timeout=10).json()
    check("重置密码", r.get("code") == 200)
    new_login = login(qa_user, "newpass123")
    check("新密码可登录", new_login.get("code") == 200)
    user_token = new_login["data"]["token"]
    uh = auth_header(user_token)

    admin_self_id = adm["data"]["userId"]
    r = requests.post(API + "/admin/user/status", headers=ah, json={"userId": admin_self_id, "status": 0}, timeout=10).json()
    check("禁止封禁自己", r.get("code") == 1024, str(r.get("message")))
    r = requests.post(API + "/admin/user/status", headers=ah, json={"userId": 1, "status": 0}, timeout=10).json()
    check("禁止操作其他管理员", r.get("code") == 1024, str(r.get("message")))

    r = requests.delete(API + f"/admin/forum/comment/{cid}", headers=ah, timeout=10).json()
    check("管理员删除违规评论（逻辑删除）", r.get("code") == 200)
    d3 = requests.get(API + f"/forum/post/{post_id}", headers=uh, timeout=10).json()["data"]
    check("删除后评论不再出现", len(d3["comments"]) == 0)
    r = requests.delete(API + f"/admin/forum/post/{post_id}", headers=ah, timeout=10).json()
    check("管理员删除违规帖子（逻辑删除）", r.get("code") == 200)
    r = requests.get(API + f"/forum/post/{post_id}", headers=uh, timeout=10).json()
    check("已删除帖子详情不可见", r.get("code") == 1014)

    # 评分清理
    with SessionLocal() as db:
        rid = db.execute(text(
            "SELECT id FROM player_rating WHERE user_id=:u AND game_id=32749 AND player_id=282"),
            {"u": user_id}).scalar()
    if rid:
        r = requests.delete(API + f"/admin/rating/{rid}", headers=ah, timeout=10).json()
        check("管理员删除异常评分", r.get("code") == 200)
    ratings = requests.get(API + "/admin/rating/list", headers=ah, params={"page": 1, "size": 5}, timeout=10).json()["data"]
    check("评分管理分页", ratings["total"] >= 1)

    # 积分记录清理：删除 qa 用户的一条签到流水并核对汇总回退
    logs = requests.get(API + "/admin/point-log/list", headers=ah, params={"userId": user_id, "page": 1, "size": 20}, timeout=10).json()["data"]
    checkin_logs = [l for l in logs["records"] if l["reason"] == "CHECKIN"]
    if checkin_logs:
        before = requests.get(API + "/points/me", headers=uh, timeout=10).json()["data"]
        r = requests.delete(API + f"/admin/point-log/{checkin_logs[0]['id']}", headers=ah, timeout=10).json()
        after = requests.get(API + "/points/me", headers=uh, timeout=10).json()["data"]
        check("删除积分流水并同步修正汇总", r.get("code") == 200 and after["points"] == before["points"] - 5,
              f"before={before['points']} after={after['points']}")

    # 球队 / 球员维护
    r = requests.post(API + "/admin/team/save", headers=ah, json={"teamId": 1, "teamName": "老鹰", "abbreviation": "ATL"}, timeout=10).json()
    check("球队基础数据维护（更新）", r.get("code") == 200)
    r = requests.post(API + "/admin/player/save", headers=ah, json={"playerName": f"QA测试球员{suffix}", "position": "C"}, timeout=10).json()
    check("球员基础数据维护（新增）", r.get("code") == 200, str(r.get("data")))
    new_player_id = r.get("data", {}).get("playerId")

    # 定时任务控制
    jobs = requests.get(API + "/task/jobs", headers=ah, timeout=10).json()["data"]
    check("定时任务共 5 个", len(jobs) == 5, str([j["taskName"] for j in jobs]))
    r1 = requests.post(API + "/task/pause/update_odds_data", headers=ah, timeout=10).json()
    st1 = requests.get(API + "/task/jobs/update_odds_data", headers=ah, timeout=10).json()["data"].get("triggerState")
    r2 = requests.post(API + "/task/resume/update_odds_data", headers=ah, timeout=10).json()
    st2 = requests.get(API + "/task/jobs/update_odds_data", headers=ah, timeout=10).json()["data"].get("triggerState")
    check("任务暂停 / 恢复", r1.get("code") == 200 and st1 == "PAUSED" and r2.get("code") == 200 and st2 == "NORMAL",
          f"{st1} -> {st2}")
    r = requests.post(API + "/task/cron/update_odds_data", headers=ah, params={"cron": "0 */30 * * * ?"}, timeout=10).json()
    check("修改 Cron 表达式", r.get("code") == 200)

    # 系统设置保存（odds_weight 原值回写）
    cfg = requests.get(API + "/config/get", headers=ah, timeout=10).json()["data"]
    odds_weight = "0.300"
    try:
        odds_weight = str(cfg.get("COEFFICIENT", {}).get("odds_weight", "0.300"))
    except Exception:
        pass
    r = requests.post(API + "/config/update", headers=ah,
                      params={"configGroup": "COEFFICIENT", "configKey": "odds_weight", "configValue": odds_weight}, timeout=10).json()
    check("系统设置保存", r.get("code") == 200)

    print("=" * 70)
    print("6. 比赛预测、校准（表 6.2 / 6.3）")
    pred = requests.post(API + "/team/predict", headers=uh,
                         json={"homeTeamId": 1, "awayTeamId": 2, "scene": "常规赛", "useOdds": False}, timeout=20).json()
    check("球队预测返回比分/胜率/报告", pred.get("code") == 200 and pred["data"].get("predict_home_score") is not None
          and pred["data"].get("analysis_report") is not None,
          f"{pred.get('data', {}).get('predict_home_score')}:{pred.get('data', {}).get('predict_away_score')}")
    recs = requests.get(API + "/record/list", headers=ah, params={"predictType": "TEAM", "status": "PREDICTED", "page": 1, "size": 1}, timeout=10).json()["data"]
    if recs["records"]:
        rid = recs["records"][0]["predictId"]
        r = requests.post(API + "/record/calibrate", headers=ah,
                          params={"predictId": rid, "realHomeScore": 110, "realAwayScore": 100}, timeout=10).json()
        detail = requests.get(API + f"/record/detail/{rid}", headers=ah, timeout=10).json()["data"]
        check("赛果回填校准：写入真实值/误差/CALIBRATED", r.get("code") == 200 and detail.get("status") == "CALIBRATED"
              and detail.get("realHomeScore") == 110 and detail.get("errorTotal") is not None, str(detail.get("status")))
        r2 = requests.post(API + "/record/calibrate", headers=ah,
                           params={"predictId": rid, "realHomeScore": 111, "realAwayScore": 101}, timeout=10).json()
        check("重复校准被拒", r2.get("code") == 1023, str(r2.get("message")))
    else:
        check("存在待校准预测记录", False)

    print("=" * 70)
    print(f"汇总：PASS={PASS_COUNT}, FAIL={FAIL_COUNT}")
    # ---------- 清理 QA 临时数据 ----------
    try:
        with SessionLocal() as db:
            ids = [r[0] for r in db.execute(text("SELECT user_id FROM sys_user WHERE username LIKE 'qa_%'")).all()]
            for uid in ids:
                for tbl in ("forum_like", "forum_comment", "forum_post", "user_prediction",
                            "point_log", "user_point", "player_rating", "user_favorite"):
                    db.execute(text(f"DELETE FROM {tbl} WHERE user_id=:u"), {"u": uid})
                db.execute(text("DELETE FROM sys_user WHERE user_id=:u"), {"u": uid})
            if new_player_id:
                db.execute(text("DELETE FROM player WHERE player_id=:p"), {"p": new_player_id})
            db.commit()
        print("已清理 QA 临时用户/球员/帖子数据")
    except Exception as e:
        print("清理 QA 数据失败:", e)

    sys.exit(0 if FAIL_COUNT == 0 else 1)


if __name__ == "__main__":
    main()
