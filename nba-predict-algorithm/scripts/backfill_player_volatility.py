"""
从 boxscore 缓存重算球员逐场得分的标准差 / 变异系数，回填 player_data.points_std / points_cv。

覆盖范围：boxscore_cache.json 覆盖的赛季（2022-23 至 2025-26）。
用法：python scripts/backfill_player_volatility.py
"""
import json
import sys
from collections import defaultdict
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))

from loguru import logger
from sqlalchemy import text

from app.db.database import SessionLocal
from config.settings import DATA_DIR


def _to_int(value):
    try:
        return int(str(value).strip())
    except (TypeError, ValueError):
        return 0


def main() -> None:
    cache_path = DATA_DIR / "espn_cache" / "boxscore_cache.json"
    if not cache_path.exists():
        logger.error(f"boxscore 缓存不存在: {cache_path}")
        sys.exit(1)
    with open(cache_path, encoding="utf-8") as f:
        cache = json.load(f)

    with SessionLocal() as db:
        rows = db.execute(text("SELECT game_id, nba_game_id, season FROM game_record")).all()
        game_season = {}
        for gid, nba_gid, season in rows:
            if nba_gid and nba_gid.startswith("espn_"):
                game_season[nba_gid[len("espn_"):]] = season

        player_rows = db.execute(text("SELECT player_id, player_name FROM player")).all()
        name_to_id = {name.strip(): pid for pid, name in player_rows if name}

    # (player_name, season) -> [points...]
    scores = defaultdict(list)
    matched_games = 0
    for espn_id, blocks in cache.items():
        season = game_season.get(espn_id)
        if not season:
            continue
        matched_games += 1
        for block in blocks or []:
            for p in block.get("players", []) or []:
                name = (p.get("name") or "").strip()
                if not name:
                    continue
                stats = p.get("stats") or {}
                pts = _to_int(stats.get("PTS"))
                scores[(name, season)].append(pts)

    updates = []
    for (name, season), pts_list in scores.items():
        pid = name_to_id.get(name)
        if not pid or len(pts_list) < 3:
            continue
        n = len(pts_list)
        mean = sum(pts_list) / n
        if mean <= 0:
            continue
        var = sum((x - mean) ** 2 for x in pts_list) / n
        std = var ** 0.5
        cv = std / mean
        updates.append({"pid": pid, "season": season, "std": round(std, 3), "cv": round(cv, 4)})

    with SessionLocal() as db:
        for u in updates:
            db.execute(
                text("UPDATE player_data SET points_std = :std, points_cv = :cv "
                     "WHERE player_id = :pid AND season = :season"),
                u,
            )
        db.commit()

    logger.info(f"boxscore 缓存命中比赛 {matched_games} 场；回填 (player_id, season) 共 {len(updates)} 行")


if __name__ == "__main__":
    main()
