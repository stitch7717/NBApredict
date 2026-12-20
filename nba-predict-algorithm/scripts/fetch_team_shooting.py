"""
从 basketball-reference 采集球队分距离投篮命中数据（Shooting 表）

数据源页面: /teams/{TLA}/{year}.html（每队 1 页，共 30 页）
分区: at_rim(篮下) / 3_10 / 10_16 / 16_3p(长两分) / 3p(三分)

注意（与 fetch_bbref_seasons.py 相同约束）:
- 必须用 curl 子进程 + Clash 代理（TLS 指纹检测，requests 会被 403）
- 每请求间隔 >= 7s；Cloudflare 质询页指数退避
- 抓取后做数量断言: 30 队 × 5 区 = 150 行，缺失会显式报错

用法: python scripts/fetch_team_shooting.py [season]  （默认 2025-26）
"""
import re
import subprocess
import sys
import time
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))

from bs4 import BeautifulSoup
from loguru import logger

from app.db.database import SessionLocal
from app.db.models import Team, TeamShootingZone

PROXY = "http://127.0.0.1:7897"
USER_AGENT = (
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
    "(KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
)
REQUEST_DELAY = 7.0
BASE = "https://www.basketball-reference.com"

# bbref 距离标签（新旧两种叫法）→ 内部 zone key
ZONE_ALIASES = [
    (r"at rim|0-3(?: ft)?", "at_rim"),
    (r"3 to <10|3-10(?: ft)?", "3_10"),
    (r"10 to <16|10-16(?: ft)?", "10_16"),
    (r"16 ft to <3-pt|16-3p", "16_3p"),
    (r"3-pt|3p", "3p"),
]

EXPECTED_ZONES = ["at_rim", "3_10", "10_16", "16_3p", "3p"]


def curl_fetch(url: str, retries: int = 3) -> str:
    """抓取页面：bbref 对 curl/requests 返回 Cloudflare 质询页，改用 Playwright 无头浏览器 + 代理。"""
    from bbref_fetch import browser_fetch
    for attempt in range(retries):
        try:
            html = browser_fetch(url)
            if len(html) >= 5000 and "Just a moment" not in html[:3000]:
                return html
            logger.warning(f"页面过小或仍为质询页({len(html)}B)，重试 ({attempt + 1}/{retries})")
        except Exception as e:
            logger.warning(f"浏览器抓取失败: {e}，重试 ({attempt + 1}/{retries})")
        time.sleep(5 * (attempt + 1))
    return ""


def normalize_zone(label: str):
    """距离标签 → 内部 zone key，无法识别返回 None"""
    for pattern, key in ZONE_ALIASES:
        if re.search(pattern, label, re.IGNORECASE):
            return key
    return None


def parse_shooting_table(html: str):
    """解析球队页 Shooting 表（Team Totals 行）与 Team and Opponent 表的 Team 行。

    bbref 现版球队页的 shooting 表为球员级明细 + tfoot 的 Team Totals 行，
    距离段字段为 pct_fga_00_03 / fg_pct_00_03 等；出手数 = 总 FGA × 出手占比。
    返回 {zone_key: (fg_made, fg_attempted, fg_pct)}。
    """
    soup = BeautifulSoup(html, "html.parser")
    table = soup.find("table", id="shooting")
    if table is None:
        return None

    totals_tr = None
    tfoot = table.find("tfoot")
    if tfoot:
        totals_tr = tfoot.find("tr")
    if totals_tr is None:
        for tr in table.find("tbody").find_all("tr"):
            name_cell = tr.find(attrs={"data-stat": "name_display"})
            if name_cell and "Team Totals" in name_cell.get_text():
                totals_tr = tr
                break
    if totals_tr is None:
        return None

    totals = {}
    for cell in totals_tr.find_all(["th", "td"]):
        stat = cell.get("data-stat")
        if stat:
            totals[stat] = cell.get_text(strip=True)

    # 球队总出手数取自 Team and Opponent 表的 Team 行
    total_fga = None
    team_table = soup.find("table", id="team_and_opponent")
    if team_table is not None:
        for tr in team_table.find("tbody").find_all("tr"):
            first = tr.find(["th", "td"])
            if first and first.get_text(strip=True) == "Team":
                fga_cell = tr.find(attrs={"data-stat": "fga"})
                if fga_cell:
                    total_fga = float(re.sub(r"[^0-9.]", "", fga_cell.get_text(strip=True)) or 0)
                break
    if not total_fga:
        return None

    zone_fields = {
        "at_rim": ("pct_fga_00_03", "fg_pct_00_03"),
        "3_10": ("pct_fga_03_10", "fg_pct_03_10"),
        "10_16": ("pct_fga_10_16", "fg_pct_10_16"),
        "16_3p": ("pct_fga_16_xx", "fg_pct_16_xx"),
        "3p": ("pct_fga_fg3a", "fg_pct_fg3a"),
    }
    result = {}
    for zone, (freq_key, pct_key) in zone_fields.items():
        try:
            freq = float(totals.get(freq_key) or 0)
            pct_text = totals.get(pct_key) or "0"
            pct = float(pct_text) if pct_text else 0.0
        except ValueError:
            continue
        att = int(round(total_fga * freq))
        made = int(round(att * pct))
        result[zone] = (made, att, pct)
    return result


def main():
    season = sys.argv[1] if len(sys.argv) > 1 else "2025-26"
    year = season[:2] + season[5:7]  # "2025-26" -> "2026"

    with SessionLocal() as db:
        teams = db.query(Team).filter(Team.status == 1).order_by(Team.team_id).all()
    logger.info(f"目标: {len(teams)} 支球队, {season} 赛季 (bbref 年份 {year})")

    inserted = 0
    failures = []
    with SessionLocal() as db:
        # bbref 球队缩写与 NBA 标准缩写差异：BKN→BRK、CHA→CHO、PHX→PHO
        bbref_abbr = {"BKN": "BRK", "CHA": "CHO", "PHX": "PHO"}
        for i, team in enumerate(teams):
            abbr = team.abbreviation
            url_abbr = bbref_abbr.get(abbr, abbr)
            url = f"{BASE}/teams/{url_abbr}/{year}.html"
            html = curl_fetch(url)
            zones = parse_shooting_table(html) if html else None
            if not zones or len(zones) < len(EXPECTED_ZONES):
                failures.append(abbr)
                logger.error(f"{abbr}: 抓取/解析失败 (zones={list(zones.keys()) if zones else None})")
            else:
                for key in EXPECTED_ZONES:
                    made, att, pct = zones[key]
                    row = db.query(TeamShootingZone).filter_by(
                        team_id=team.team_id, season=season, zone=key,
                    ).first()
                    if row is None:
                        row = TeamShootingZone(team_id=team.team_id, season=season, zone=key)
                        db.add(row)
                    row.fg_made = made
                    row.fg_attempted = att
                    row.fg_percentage = pct
                inserted += len(EXPECTED_ZONES)
                logger.info(f"{abbr}: 5 区入库 OK (篮下 {zones['at_rim'][2]:.1%})")
            time.sleep(REQUEST_DELAY)
        db.commit()

    # 数量断言：30 队 × 5 区 = 150 行（失败显式报错，不静默）
    with SessionLocal() as db:
        total = db.query(TeamShootingZone).filter_by(season=season).count()
    expected = len(teams) * len(EXPECTED_ZONES)
    logger.info(f"完成: 插入/更新 {inserted} 行, 库中该赛季共 {total} 行 (预期 {expected})")
    if failures:
        logger.error(f"失败球队({len(failures)}): {failures} — 请重跑或检查代理")
        sys.exit(1)
    if total < expected:
        logger.error(f"数量断言失败: {total} < {expected}")
        sys.exit(1)
    logger.info("数量断言通过")


if __name__ == "__main__":
    main()
