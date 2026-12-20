"""前端页面冒烟测试（Playwright）：登录态注入、逐页打开、收集 Console 错误并截图。

前提：后端(8080)、算法层(8000)、Vite(3000) 均已启动。
用法： python scripts/ui_smoke_test.py
截图输出： C:\\Users\\stitch77\\Desktop\\论文\\_work\\screenshots_real
"""
import json
import sys
from pathlib import Path

import requests
from playwright.sync_api import sync_playwright

WEB = "http://localhost:3000"
API = "http://localhost:8080/api"
OUT = Path(r"C:\Users\stitch77\Desktop\论文\_work\screenshots_real")
OUT.mkdir(parents=True, exist_ok=True)


def api_login(username, password, role=None):
    body = {"username": username, "password": password}
    if role:
        body["role"] = role
    r = requests.post(API + "/auth/login", json=body, timeout=10).json()
    if r.get("code") != 200:
        raise RuntimeError(f"login failed: {username} {r}")
    return r["data"]


def set_auth(page, auth, frontend_role):
    page.goto(WEB + "/entry", wait_until="domcontentloaded")
    page.evaluate(
        """([role, token, user]) => {
            localStorage.setItem('nba-predict-role', role);
            localStorage.setItem('nba-predict-token', token);
            localStorage.setItem('nba-predict-user', JSON.stringify(user));
        }""",
        [frontend_role, auth["token"], {
            "userId": auth["userId"], "username": auth["username"], "nickname": auth["nickname"]
        }],
    )


def run():
    user = api_login("demo01", "demo123456")
    admin = api_login("admin_test", "admin123")
    # 选一场有 boxscore 的已结束比赛、一场未开始的演示比赛、一个帖子
    boxscore_game = requests.get("http://localhost:8000/data/games/32749/boxscore", timeout=10).json()
    assert boxscore_game.get("hasBoxscore"), "32749 无 boxscore"
    import sys as _s
    _s.path.insert(0, str(Path(__file__).resolve().parent.parent / "nba-predict-algorithm"))
    from sqlalchemy import text
    from app.db.database import SessionLocal
    with SessionLocal() as db:
        sched = db.execute(text(
            "SELECT game_id FROM game_record WHERE nba_game_id LIKE 'seed_sched_%' ORDER BY game_id")).all()
        post = db.execute(text(
            "SELECT post_id FROM forum_post WHERE is_deleted=0 AND JSON_LENGTH(image_urls) > 0 ORDER BY post_id DESC LIMIT 1")).scalar()
    sched_game = sched[0][0]

    console_errors = []
    results = []

    with sync_playwright() as p:
        browser = p.chromium.launch(headless=True)
        ctx = browser.new_context(viewport={"width": 1440, "height": 900}, device_scale_factor=1)
        page = ctx.new_page()
        page.on("console", lambda msg: console_errors.append(f"[{msg.type}] {msg.text}") if msg.type == "error" else None)
        page.on("pageerror", lambda err: console_errors.append(f"[pageerror] {err}"))

        def visit(name, path, auth, role, selector=None, wait_ms=1200, click=None, shot=True):
            set_auth(page, auth, role)
            page.goto(WEB + path, wait_until="domcontentloaded")
            try:
                page.wait_for_load_state("networkidle", timeout=12000)
            except Exception:
                pass
            page.wait_for_timeout(wait_ms)
            if click:
                for text in click:
                    try:
                        page.get_by_text(text, exact=False).first.click(timeout=4000)
                        page.wait_for_timeout(1200)
                    except Exception as e:
                        results.append((name, f"click '{text}' failed: {str(e)[:80]}"))
            ok = True
            if selector:
                try:
                    page.wait_for_selector(selector, timeout=8000)
                except Exception:
                    ok = False
            if shot:
                page.screenshot(path=str(OUT / f"{name}.png"), full_page=False)
            results.append((name, "OK" if ok else f"SELECTOR_MISSING {selector}"))

        visit("01_home", "/", user, "guest", "body")
        visit("00_predict", "/predict", user, "guest", ".predict-page")
        visit("02_forum_list", "/forum", user, "guest", ".post-card")
        if post:
            visit("03_forum_detail", f"/forum/{post}", user, "guest", ".post-detail")
        visit("04_leaderboard", "/leaderboard", user, "guest", ".leaderboard-page")
        visit("05_profile", "/profile", user, "guest", ".profile-page")
        visit("06_stats", "/stats", user, "guest", ".stats-page")
        visit("07_game_rating", f"/game/32749", user, "guest", "body", click=["球员评分"])
        visit("08_game_predict", f"/game/{sched_game}", user, "guest", "body")
        visit("09_admin", "/admin", admin, "admin", ".admin-page")
        visit("10_task", "/task", admin, "admin", ".task-page")
        visit("11_record", "/record", admin, "admin", ".record-page")
        visit("12_team_detail", "/team/detail/1", user, "guest", ".ability-radar")
        visit("13_player_detail", "/player/detail/284", user, "guest", ".ability-radar")

        browser.close()

    print("=" * 60)
    for name, status in results:
        print(f"{name}: {status}")
    print("=" * 60)
    if console_errors:
        print("CONSOLE ERRORS:")
        for e in console_errors:
            print(" ", e[:300])
    else:
        print("无 Console 错误")
    print("Screenshots ->", OUT)


if __name__ == "__main__":
    run()
