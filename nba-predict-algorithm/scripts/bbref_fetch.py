"""
basketball-reference 页面抓取（Playwright 无头浏览器 + Clash 代理）。

背景：bbref 对 curl / requests 直接返回 Cloudflare 质询页（"Just a moment..."，403），
而真实浏览器内核可以自动通过 JS 质询。本模块在进程内复用同一个 Chromium 实例，
供 fetch_team_shooting.py / fetch_bbref_seasons.py 抓取球队名单页、投篮分区页与赛季数据页。

依赖：playwright（已在 nba-predict-algorithm/venv 中安装），Clash 代理 127.0.0.1:7897。
"""
import atexit
import time

PROXY = "http://127.0.0.1:7897"
USER_AGENT = (
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
    "(KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
)

_state = {}


def _ensure_browser():
    if "page" in _state:
        return _state["page"]
    from playwright.sync_api import sync_playwright

    pw = sync_playwright().start()
    browser = pw.chromium.launch(headless=True, proxy={"server": PROXY})
    ctx = browser.new_context(user_agent=USER_AGENT, locale="en-US")
    page = ctx.new_page()
    _state.update(pw=pw, browser=browser, ctx=ctx, page=page)
    atexit.register(close_browser)
    return page


def close_browser():
    for key in ("ctx", "browser"):
        try:
            _state.get(key, None) and _state[key].close()
        except Exception:
            pass
    try:
        _state.get("pw", None) and _state["pw"].stop()
    except Exception:
        pass
    _state.clear()


def browser_fetch(url: str, timeout_ms: int = 45000, retries: int = 2) -> str:
    """用无头 Chromium 打开页面，等待 Cloudflare 质询通过后返回完整 HTML。"""
    last_err = None
    for attempt in range(retries):
        try:
            page = _ensure_browser()
            page.goto(url, timeout=timeout_ms, wait_until="domcontentloaded")
            # 若仍在质询页，等待 JS 质询自动完成
            for _ in range(8):
                title = (page.title() or "").lower()
                html = page.content()
                if "just a moment" not in title and len(html) > 5000:
                    return html
                page.wait_for_timeout(2500)
            html = page.content()
            if len(html) > 5000 and "Just a moment" not in html[:3000]:
                return html
            last_err = f"仍处于质询页 len={len(html)}"
        except Exception as e:
            last_err = str(e)[:200]
            try:
                close_browser()
            except Exception:
                pass
        time.sleep(2 + attempt * 3)
    raise RuntimeError(f"bbref 页面抓取失败 {url}: {last_err}")
