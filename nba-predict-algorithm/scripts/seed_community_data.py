"""
社区演示数据种子脚本（论坛 / 用户预测 / 积分 / 评分 / 关注）。

用法（需后端在 localhost:8080 运行，以便用 /auth/register 创建演示账号）：
    SEED_DEMO_PASSWORD=你的演示口令 python scripts/seed_community_data.py

说明：
- 幂等：可重复执行，会先清理演示用户（demo01..demo10）的演示数据再重建；
- 写入 4 场 SCHEDULED 演示比赛（nba_game_id 以 seed_sched_ 开头），用于用户预测演示；
- 生成简单 PNG 图片到 nba-predict-backend/uploads/forum/seed/，论坛帖子引用 /api/uploads/forum/seed/xxx.png。
"""
import json
import os
import random
import struct
import sys
import zlib
from datetime import datetime, timedelta
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))

import requests
from loguru import logger
from sqlalchemy import text

from app.db.database import SessionLocal
from config.settings import DATA_DIR

API_BASE = os.getenv("SEED_API_BASE", "http://localhost:8080/api")
UPLOAD_DIR = Path(__file__).resolve().parent.parent.parent / "nba-predict-backend" / "uploads" / "forum" / "seed"
DEMO_USERS = [f"demo{i:02d}" for i in range(1, 11)]
DEMO_NICKNAMES = ["篮球老炮", "三分雨", "篮下巨兽", "战术板", "数据帝",
                  "替补席", "绝杀时刻", "快攻手", "防守专家", "看球日记"]

POST_TITLES = [
    "今晚这场怎么看？", "主队防守效率最近提升明显", "季后赛强度真的不一样",
    "聊聊最近的状态波动", "这个赛季的黑马球队", "预测一下明天的焦点战",
    "交易截止日后的阵容变化", "三分命中率与节奏的关系", "背靠背比赛的影响有多大",
    "年轻球员成长观察", "关键时刻谁来接管比赛", "内线对决谁更占优",
    "数据党进来讨论一下", "主场优势还明显吗", "轮换阵容的深度对比",
    "复盘昨晚的比赛", "防守端的一个细节", "进攻效率背后的故事",
]
POST_CONTENTS = [
    "看了最近几场比赛的数据，感觉球队的进攻节奏明显加快了，分享一点个人看法，欢迎讨论。",
    "这场的防守策略很有意思，换防之后对手的三分出手少了很多，数据上也能看出来。",
    "从高阶数据看，这支队最近的净效率在稳步提升，替补席的贡献不容忽视。",
    "个人觉得主场优势在季后赛里会被进一步放大，大家怎么看？",
    "昨晚的比赛太精彩了，最后一攻的处理值得复盘，欢迎一起聊聊。",
    "休赛期的补强效果开始显现，新援和球队体系的磨合越来越好了。",
    "对比了两队的近十场表现，进攻端的差距主要集中在三分线外。",
    "背靠背的第二场体能影响确实大，第四节的防守强度明显下降。",
]
COMMENT_CONTENTS = [
    "同意，数据上确实能看出来", "这个角度有意思", "我觉得还要看对手强度",
    "顶一个，分析得不错", "不太认同，样本还是太小", "期待下一场的表现",
    "这波分析很专业", "哈哈哈说得好", "同感，最近状态确实在回升",
]


def make_png(path: Path, seed: int) -> None:
    """用标准库生成一张 320x200 渐变 PNG（不依赖 Pillow）。"""
    w, h = 320, 200
    r0, g0, b0 = 29 + (seed * 37) % 120, 66 + (seed * 53) % 100, 138
    rows = []
    for y in range(h):
        row = bytearray([0])  # filter type 0
        for x in range(w):
            r = min(255, r0 + (x * 60) // w)
            g = min(255, g0 + (y * 60) // h)
            b = min(255, b0 + ((x + y) * 30) // (w + h))
            row += bytes((r, g, b))
        rows.append(bytes(row))
    raw = b"".join(rows)

    def chunk(tag, data):
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)

    png = b"\x89PNG\r\n\x1a\n"
    png += chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 2, 0, 0, 0))
    png += chunk(b"IDAT", zlib.compress(raw, 6))
    png += chunk(b"IEND", b"")
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(png)


def ensure_demo_users(password: str) -> dict:
    """通过后端注册接口创建演示用户（已存在则从 DB 取 user_id），返回 username -> user_id。"""
    result = {}
    for username, nickname in zip(DEMO_USERS, DEMO_NICKNAMES):
        try:
            r = requests.post(f"{API_BASE}/auth/register",
                              json={"username": username, "password": password, "nickname": nickname}, timeout=8)
            body = r.json()
            if body.get("code") == 200:
                result[username] = body["data"]["userId"]
                continue
        except Exception as e:
            logger.warning(f"调用注册接口失败（{username}）: {e}")
        with SessionLocal() as db:
            row = db.execute(text("SELECT user_id FROM sys_user WHERE username=:u"), {"u": username}).first()
            if row:
                result[username] = row[0]
            else:
                logger.error(f"演示用户创建失败且库中不存在: {username}")
    return result


def seed() -> None:
    random.seed(20261220)
    password = os.getenv("SEED_DEMO_PASSWORD")
    if not password:
        logger.error("请通过环境变量 SEED_DEMO_PASSWORD 指定演示账号口令，再运行本脚本")
        sys.exit(1)

    users = ensure_demo_users(password)
    if len(users) < 10:
        logger.error(f"仅创建/找到 {len(users)} 个演示用户，退出")
        sys.exit(1)
    user_ids = list(users.values())

    # 生成演示图片
    image_urls = []
    for i in range(1, 17):
        p = UPLOAD_DIR / f"seed_{i:02d}.png"
        make_png(p, i)
        image_urls.append(f"/api/uploads/forum/seed/seed_{i:02d}.png")

    now = datetime.now()
    with SessionLocal() as db:
        # ---------- 清理旧演示数据（幂等） ----------
        for uid in user_ids:
            db.execute(text("DELETE FROM forum_like WHERE user_id = :u"), {"u": uid})
            db.execute(text("DELETE FROM forum_comment WHERE user_id = :u"), {"u": uid})
            db.execute(text("DELETE FROM forum_post WHERE user_id = :u"), {"u": uid})
            db.execute(text("DELETE FROM user_prediction WHERE user_id = :u"), {"u": uid})
            db.execute(text("DELETE FROM point_log WHERE user_id = :u"), {"u": uid})
            db.execute(text("DELETE FROM user_point WHERE user_id = :u"), {"u": uid})
            db.execute(text("DELETE FROM player_rating WHERE user_id = :u"), {"u": uid})
            db.execute(text("DELETE FROM user_favorite WHERE user_id = :u"), {"u": uid})
        # 帖子被删除后可能残留其他用户对演示帖的点赞/评论（统一清理指向已不存在帖子的行）
        db.execute(text("DELETE FROM forum_comment WHERE post_id NOT IN (SELECT post_id FROM forum_post)"))
        db.execute(text("DELETE FROM forum_like WHERE target_type='POST' AND target_id NOT IN (SELECT post_id FROM forum_post)"))
        db.execute(text("DELETE FROM forum_like WHERE target_type='COMMENT' AND target_id NOT IN (SELECT comment_id FROM forum_comment)"))
        db.execute(text("DELETE FROM game_record WHERE nba_game_id LIKE 'seed_sched_%'"))
        db.commit()

        # ---------- 演示比赛（SCHEDULED） ----------
        scheduled_games = []
        pairings = [(1, 2, 6), (3, 4, 7), (5, 6, 8), (9, 10, 9)]
        for idx, (home_id, away_id, days) in enumerate(pairings, start=1):
            gd = (now + timedelta(days=days)).date()
            res = db.execute(text(
                "INSERT INTO game_record (nba_game_id, season, game_date, game_type, home_team_id, away_team_id, "
                "home_score, away_score, home_win, score_diff, total_score, status, is_playoff, create_time, update_time) "
                "VALUES (:nba, '2026-27', :d, 'REGULAR', :h, :a, 0, 0, 0, 0, 0, 'SCHEDULED', 0, NOW(), NOW())"),
                {"nba": f"seed_sched_{idx}", "d": gd, "h": home_id, "a": away_id})
            scheduled_games.append(res.lastrowid)

        # 选择已结束比赛（2025-26，近 60 场有比分）用于历史预测结算
        finished = db.execute(text(
            "SELECT game_id, home_win FROM game_record WHERE status='FINISHED' AND season='2025-26' "
            "AND home_win IS NOT NULL ORDER BY game_date DESC LIMIT 60")).all()

        # ---------- 用户预测 + 积分 + 流水 ----------
        hit_rates = [0.75, 0.70, 0.65, 0.60, 0.58, 0.55, 0.50, 0.45, 0.40, 0.35]
        for idx, uid in enumerate(user_ids):
            n_hist = 14 - (idx % 5)          # 至少 10 场，满足命中率榜门槛
            pts = 0
            total = 0
            hit = 0
            for j in range(n_hist):
                gid, home_win = finished[(idx * 7 + j * 3) % len(finished)]
                home_win = 1 if home_win == 1 else 0
                want_home = random.random() < hit_rates[idx]
                pick = "HOME" if want_home else "AWAY"
                is_hit = (pick == "HOME") == (home_win == 1)
                change = 10 if is_hit else -10
                ctime = now - timedelta(days=random.randint(1, 60), hours=random.randint(0, 20))
                stime = ctime + timedelta(hours=3)
                res = db.execute(text(
                    "INSERT INTO user_prediction (user_id, game_id, pick, result, points_change, create_time, settle_time) "
                    "VALUES (:u, :g, :p, :r, :c, :ct, :st)"),
                    {"u": uid, "g": gid, "p": pick, "r": "HIT" if is_hit else "MISS",
                     "c": change, "ct": ctime, "st": stime})
                pred_id = res.lastrowid
                db.execute(text(
                    "INSERT INTO point_log (user_id, change_amount, reason, ref_id, create_time) "
                    "VALUES (:u, :c, :r, :ref, :ct)"),
                    {"u": uid, "c": change, "r": "PREDICT_HIT" if is_hit else "PREDICT_MISS",
                     "ref": pred_id, "ct": stime})
                pts += change
                total += 1
                hit += 1 if is_hit else 0

            # 对 1 场未开始比赛提交 PENDING 预测
            if scheduled_games:
                gid = scheduled_games[idx % len(scheduled_games)]
                pick = "HOME" if idx % 2 == 0 else "AWAY"
                db.execute(text(
                    "INSERT INTO user_prediction (user_id, game_id, pick, result, create_time) "
                    "VALUES (:u, :g, :p, 'PENDING', :ct)"),
                    {"u": uid, "g": gid, "p": pick, "ct": now - timedelta(hours=idx + 1)})

            # 签到流水（历史）
            for d in range(1, 4):
                ctime = now - timedelta(days=d)
                db.execute(text(
                    "INSERT INTO point_log (user_id, change_amount, reason, create_time) "
                    "VALUES (:u, 5, 'CHECKIN', :ct)"), {"u": uid, "ct": ctime})
                pts += 5
            db.execute(text(
                "INSERT INTO user_point (user_id, points, total_predict, hit_count, last_checkin, checkin_streak) "
                "VALUES (:u, :p, :t, :h, :lc, :st)"),
                {"u": uid, "p": pts, "t": total, "h": hit,
                 "lc": (now - timedelta(days=1)).date(), "st": idx % 4 + 1})

        # ---------- 关注球队 ----------
        for idx, uid in enumerate(user_ids):
            for tid in [(idx % 30) + 1, ((idx * 3 + 5) % 30) + 1]:
                db.execute(text(
                    "INSERT IGNORE INTO user_favorite (user_id, team_id, create_time) VALUES (:u, :t, :ct)"),
                    {"u": uid, "t": tid, "ct": now - timedelta(days=idx + 1)})

        # ---------- 论坛帖子 / 评论 / 点赞 ----------
        post_ids = []
        for i in range(70):
            uid = user_ids[i % len(user_ids)]
            ctime = now - timedelta(days=random.randint(0, 89), hours=random.randint(0, 20))
            if i >= 65:  # 最近 5 帖放在今天，供“今日新帖”统计
                ctime = now - timedelta(hours=random.randint(1, 20))
            imgs = []
            if random.random() < 0.75:
                k = random.choice([1, 2, 2, 3])
                imgs = random.sample(image_urls, k)
            title = f"{POST_TITLES[i % len(POST_TITLES)]}（{i + 1}）"
            content = POST_CONTENTS[i % len(POST_CONTENTS)] + "\n\n" + f"第 {i + 1} 条讨论，欢迎大家一起交流 🏀"
            res = db.execute(text(
                "INSERT INTO forum_post (user_id, title, content, image_urls, view_count, like_count, comment_count, "
                "create_time, is_deleted) VALUES (:u, :t, :c, :img, :v, 0, 0, :ct, 0)"),
                {"u": uid, "t": title, "c": content, "img": json.dumps(imgs, ensure_ascii=False),
                 "v": random.randint(5, 300), "ct": ctime})
            post_id = res.lastrowid
            post_ids.append(post_id)

            # 评论与二级回复
            n_comments = random.randint(1, 4)
            for _ in range(n_comments):
                c_uid = random.choice(user_ids)
                c_time = ctime + timedelta(hours=random.randint(1, 40))
                c_res = db.execute(text(
                    "INSERT INTO forum_comment (post_id, user_id, parent_id, content, like_count, create_time, is_deleted) "
                    "VALUES (:p, :u, NULL, :c, 0, :ct, 0)"),
                    {"p": post_id, "u": c_uid, "c": random.choice(COMMENT_CONTENTS) + " 🏀", "ct": c_time})
                cid = c_res.lastrowid
                db.execute(text("UPDATE forum_post SET comment_count = comment_count + 1 WHERE post_id=:p"), {"p": post_id})
                if random.random() < 0.4:
                    r_time = c_time + timedelta(minutes=random.randint(5, 180))
                    db.execute(text(
                        "INSERT INTO forum_comment (post_id, user_id, parent_id, content, like_count, create_time, is_deleted) "
                        "VALUES (:p, :u, :pid, :c, 0, :ct, 0)"),
                        {"p": post_id, "u": random.choice(user_ids), "pid": cid,
                         "c": random.choice(COMMENT_CONTENTS), "ct": r_time})
                    db.execute(text("UPDATE forum_post SET comment_count = comment_count + 1 WHERE post_id=:p"), {"p": post_id})

            # 点赞（唯一约束）
            n_likes = random.randint(0, 6)
            like_users = random.sample(user_ids, n_likes)
            for lu in like_users:
                db.execute(text(
                    "INSERT IGNORE INTO forum_like (user_id, target_type, target_id, create_time) "
                    "VALUES (:u, 'POST', :p, :ct)"), {"u": lu, "p": post_id, "ct": ctime + timedelta(minutes=30)})
            db.execute(text("UPDATE forum_post SET like_count = :n WHERE post_id=:p"), {"n": n_likes, "p": post_id})

        # ---------- 球员评分（找一场有 boxscore 的已结束比赛） ----------
        cache_path = DATA_DIR / "espn_cache" / "boxscore_cache.json"
        rating_game_id = None
        rating_players = []
        if cache_path.exists():
            cache = json.load(open(cache_path, encoding="utf-8"))
            rows = db.execute(text(
                "SELECT game_id, nba_game_id, home_team_id, away_team_id FROM game_record "
                "WHERE status='FINISHED' AND season='2025-26' ORDER BY game_date DESC LIMIT 300")).all()
            chosen = None
            for r in rows:
                key = (r.nba_game_id or "").replace("espn_", "")
                if key in cache:
                    chosen = r
                    break
            if chosen:
                rating_game_id = chosen.game_id
                blocks = cache[(chosen.nba_game_id or "").replace("espn_", "")]
                names = []
                for b in blocks[:2]:
                    for p in (b.get("players") or [])[:3]:
                        nm = (p.get("name") or "").strip()
                        if nm:
                            names.append(nm)
                if names:
                    placeholders = ",".join([f":n{i}" for i in range(len(names))])
                    params = {f"n{i}": nm for i, nm in enumerate(names)}
                    pid_rows = db.execute(text(
                        f"SELECT player_id, player_name FROM player WHERE player_name IN ({placeholders})"), params).all()
                    rating_players = [(r[0], r[1]) for r in pid_rows]

        if rating_game_id and rating_players:
            for pi, (pid, _pname) in enumerate(rating_players[:6]):
                # 排序靠前的球员均分更高（用于演示全场 / 队内 MVP）
                base = 5.0 - pi * 0.4
                for ui, uid in enumerate(user_ids[:6]):
                    stars = max(0.5, min(5.0, round((base - (ui % 3) * 0.5) * 2) / 2))
                    score = round(stars * 2, 1)
                    db.execute(text(
                        "INSERT INTO player_rating (user_id, game_id, player_id, stars, score, create_time, update_time) "
                        "VALUES (:u, :g, :p, :s, :sc, :ct, :ct)"),
                        {"u": uid, "g": rating_game_id, "p": pid, "s": stars, "sc": score,
                         "ct": now - timedelta(days=2)})
        db.commit()

        logger.info("=" * 60)
        logger.info(f"演示用户: {len(user_ids)} 个（demo01..demo10，口令来自环境变量）")
        logger.info(f"演示比赛: {len(scheduled_games)} 场 SCHEDULED；评分比赛 gameId={rating_game_id}（可评分球员 {len(rating_players)} 人）")
        logger.info(f"论坛帖子: {len(post_ids)} 条（含评论/回复/点赞/图片）")
        logger.info("种子数据写入完成")


if __name__ == "__main__":
    seed()
