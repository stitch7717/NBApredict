"""
从 ESPN 球队名单接口回填球员基础资料（身高 / 体重 / 生日 / 年龄 / 球衣号 / 球龄），
并同步回填 player_roster 的身高 / 体重 / 球龄。

说明：
- basketball-reference 当前返回 Cloudflare 质询页（直连与代理均 403），
  因此改用项目已有的 ESPN 数据源（ESPN 名单接口无需代理，30 支球队 30 次请求）；
- 只回填空缺字段，不覆盖已存在的值；player.team_id 不做改动（避免休赛期阵容变化污染 2025-26 数据）；
- 用法：python scripts/backfill_player_bio_espn.py
"""
import re
import sys
import time
import unicodedata
from datetime import date, datetime
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))

import requests
from loguru import logger
from sqlalchemy import text

from app.db.database import SessionLocal
from app.db.models import Player, PlayerRoster

# 内部 team_id -> ESPN 缩写（与 fetch_rosters.py 保持一致）
TEAM_ABBR_MAP = {
    1: "ATL", 2: "BOS", 3: "BKN", 4: "CHA", 5: "CHI",
    6: "CLE", 7: "DET", 8: "IND", 9: "MIA", 10: "MIL",
    11: "NY", 12: "ORL", 13: "PHI", 14: "TOR",
    15: "WSH", 16: "DAL", 17: "DEN",
    18: "GS", 19: "HOU", 20: "LAC", 21: "LAL", 22: "MEM", 23: "MIN",
    24: "NO", 25: "OKC", 26: "PHX", 27: "POR", 28: "SAC",
    29: "SA", 30: "UTAH",
}
ROSTER_URL = "https://site.api.espn.com/apis/site/v2/sports/basketball/nba/teams/{abbr}/roster"
HEADERS = {"User-Agent": "Mozilla/5.0 (Windows NT 10.0; Win64; x64) Chrome/126.0.0.0 Safari/537.36"}


def norm_name(value: str) -> str:
    s = unicodedata.normalize("NFKD", value or "").encode("ascii", "ignore").decode().lower()
    return re.sub(r"[^a-z ]", "", s).strip()


def age_from_birth(birth: date, today: date) -> int:
    years = today.year - birth.year
    if (today.month, today.day) < (birth.month, birth.day):
        years -= 1
    return max(years, 0)


def fetch_roster(abbr: str, retries: int = 3):
    for i in range(retries):
        try:
            r = requests.get(ROSTER_URL.format(abbr=abbr), headers=HEADERS, timeout=15)
            if r.status_code == 200:
                return r.json().get("athletes", []) or []
            logger.warning(f"ESPN roster {abbr} HTTP {r.status_code}，重试 {i + 1}/{retries}")
        except Exception as e:
            logger.warning(f"ESPN roster {abbr} 请求失败: {e}，重试 {i + 1}/{retries}")
        time.sleep(1.5)
    return []


def main() -> None:
    today = date.today()
    with SessionLocal() as db:
        players = db.query(Player).all()
        name_map = {}
        for p in players:
            for nm in (p.player_name, p.player_name_en):
                if nm:
                    name_map.setdefault(norm_name(nm), p)

        stats = {"teams": 0, "athletes": 0, "matched": 0,
                 "height": 0, "weight": 0, "birth": 0, "age": 0, "jersey": 0, "experience": 0}
        unmatched = []
        matched_players = {}

        for team_id, abbr in TEAM_ABBR_MAP.items():
            athletes = fetch_roster(abbr)
            if athletes:
                stats["teams"] += 1
            stats["athletes"] += len(athletes)
            for a in athletes:
                display = (a.get("displayName") or "").strip()
                p = name_map.get(norm_name(display))
                if p is None:
                    unmatched.append(display)
                    continue
                stats["matched"] += 1
                matched_players[p.player_id] = a

                try:
                    h_in = float(a.get("height") or 0)
                    if p.height is None and h_in > 0:
                        p.height = round(h_in * 2.54, 1)
                        stats["height"] += 1
                    w_lb = float(a.get("weight") or 0)
                    if p.weight is None and w_lb > 0:
                        p.weight = round(w_lb * 0.45359237, 1)
                        stats["weight"] += 1
                except (TypeError, ValueError):
                    pass

                dob = a.get("dateOfBirth")
                if p.birth_date is None and dob:
                    try:
                        p.birth_date = datetime.strptime(str(dob)[:10], "%Y-%m-%d").date()
                        stats["birth"] += 1
                    except ValueError:
                        pass
                if p.age is None and a.get("age") is not None:
                    try:
                        p.age = int(a["age"])
                        stats["age"] += 1
                    except (TypeError, ValueError):
                        pass
                jersey = a.get("jersey")
                if p.jersey_number is None and jersey and str(jersey).strip().isdigit():
                    p.jersey_number = int(str(jersey).strip())
                    stats["jersey"] += 1
                exp = (a.get("experience") or {}).get("years") if isinstance(a.get("experience"), dict) else None
                if p.experience is None and exp is not None:
                    try:
                        p.experience = int(exp)
                        stats["experience"] += 1
                    except (TypeError, ValueError):
                        pass

        # 生日已知但年龄为空：按当前日期计算年龄
        extra_age = 0
        for p in players:
            if p.age is None and p.birth_date is not None:
                p.age = age_from_birth(p.birth_date, today)
                extra_age += 1
                stats["age"] += 1
        db.commit()

        # 用 player 表已有/刚回填的身高体重，批量回填 player_roster 的所有赛季行
        res = db.execute(text(
            "UPDATE player_roster pr JOIN player p ON pr.player_id = p.player_id "
            "SET pr.height = COALESCE(pr.height, p.height), "
            "    pr.weight = COALESCE(pr.weight, p.weight) "
            "WHERE (pr.height IS NULL AND p.height IS NOT NULL) "
            "   OR (pr.weight IS NULL AND p.weight IS NOT NULL)"
        ))
        roster_hw = res.rowcount

        # 球龄：按赛季开始年份 - 首秀年份（来自 ESPN debutYear），填 player_roster.experience
        roster_exp = 0
        for p in players:
            a = matched_players.get(p.player_id)
            if not a:
                continue
            debut = a.get("debutYear")
            if debut is None:
                continue
            try:
                debut_year = int(debut)
            except (TypeError, ValueError):
                continue
            rows = db.query(PlayerRoster).filter(PlayerRoster.player_id == p.player_id).all()
            for row in rows:
                if row.experience is not None or not row.season:
                    continue
                try:
                    start_year = int(str(row.season)[:4])
                except ValueError:
                    continue
                row.experience = max(0, start_year - debut_year)
                roster_exp += 1
        db.commit()

        unmatched_unique = sorted(set(unmatched))
        logger.info("=" * 60)
        logger.info(
            f"ESPN 名单请求: {stats['teams']}/30 队, 球员 {stats['athletes']} 人次, 匹配 {stats['matched']} 人次")
        logger.info(
            f"player 表回填: height={stats['height']}, weight={stats['weight']}, birth_date={stats['birth']}, "
            f"age={stats['age']}（其中由生日计算 {extra_age}）, jersey={stats['jersey']}, experience={stats['experience']}")
        logger.info(f"player_roster 回填: height/weight 更新 {roster_hw} 行, experience 更新 {roster_exp} 行")
        logger.info(f"未匹配球员姓名 {len(unmatched_unique)} 个（多为 2026-27 新秀/非数据库球员）: {unmatched_unique[:15]}")
        logger.info("=" * 60)


if __name__ == "__main__":
    main()
