"""
赔率服务 - 真实赔率换算与数据源评估
"""
from loguru import logger
from typing import Optional
from datetime import date, datetime

from app.models.schemas import OddsCalculateRequest, OddsCalculateResponse
from app.db.team_dao import TeamDAO
from app.db.config_dao import ConfigDAO
from config.settings import ODDS_SOURCE_CONFIG


class OddsService:

    def __init__(self):
        self.team_dao = TeamDAO()
        self.config_dao = ConfigDAO()

    @staticmethod
    def _odds_to_raw_prob(odds: float) -> float:
        """将美国式赔率（如 -150 / +130）或欧式小数赔率（如 1.91）统一换算为隐含概率"""
        if odds is None or odds == 0:
            return 0.5
        if odds <= -100:
            return (-odds) / (-odds + 100.0)
        if odds >= 100:
            return 100.0 / (odds + 100.0)
        if odds > 1.0:
            return 1.0 / odds
        return 0.5

    def calculate(self, request: OddsCalculateRequest) -> OddsCalculateResponse:
        """
        赔率换算（兼容美国式赔率与欧式小数赔率）:
        1. 赔率 -> 去抽水市场隐含胜率
        2. 让分盘 -> 分差修正系数
        3. 大小分盘 -> 总分修正系数
        """
        raw_h = self._odds_to_raw_prob(request.home_win_odds)
        raw_a = self._odds_to_raw_prob(request.away_win_odds)
        total_implied = raw_h + raw_a
        if total_implied <= 0:
            home_raw, away_raw = 0.5, 0.5
        else:
            home_raw = raw_h / total_implied
            away_raw = raw_a / total_implied

        home_win_prob = round(home_raw, 3)
        away_win_prob = round(away_raw, 3)

        coeffs = self.config_dao.get_coefficients()
        base = coeffs.get("home_coeff", 1.055)

        home_win_coeff = round(base * (0.8 + home_win_prob * 0.4), 3)
        away_win_coeff = round((2 - base) * (0.8 + away_win_prob * 0.4), 3)

        total_coeff = None
        diff_coeff = None

        if request.total_line:
            base_total = 215.0
            total_coeff = round(request.total_line / base_total, 3)

        if request.handicap_line:
            diff_coeff = round(1.0 + (request.handicap_line * 0.012), 3)

        return OddsCalculateResponse(
            home_win_prob=home_win_prob,
            away_win_prob=away_win_prob,
            home_win_coeff=home_win_coeff,
            away_win_coeff=away_win_coeff,
            total_coeff=total_coeff,
            diff_coeff=diff_coeff,
        )

    def evaluate_sources(self) -> dict:
        """
        评估赔率数据源（五维加权）：
        1. MAE 得分(40%)：让分盘口与真实分差（主队得分 - 客队得分）的平均绝对误差，100 - MAE×5
        2. 市场校准度(30%)：十分位分桶内平均预测概率与实际胜率的偏差
        3. 数据完整性(15%)：胜负概率 / 让分盘 / 大小分盘三项非空率
        4. 更新及时性(10%)：数据采集时间早于比赛日期的占比（历史归档数据为 0）
        5. 稳定性(5%)：各赛季完整性覆盖率的标准差（越小越稳定）
        评估结果写回 odds_source，供管理页展示与主数据源切换参考。
        """
        from sqlalchemy import text
        from app.db.database import SessionLocal
        from app.db.models import OddsSource

        sources_result = []
        with SessionLocal() as db:
            sources = db.query(OddsSource).filter(OddsSource.status == "ACTIVE").all()

            for src in sources:
                rows = db.execute(text(
                    "SELECT o.home_win_prob, o.handicap_line, o.total_line, g.home_win, g.season, "
                    "       o.create_time, g.game_date, g.home_score, g.away_score "
                    "FROM odds_data o JOIN game_record g ON o.game_id = g.game_id "
                    "WHERE o.source_id = :sid AND g.status = 'FINISHED' AND g.home_win IS NOT NULL"
                ), {"sid": src.source_id}).all()

                if rows:
                    n = len(rows)
                    prob_pairs = [(float(r[0]), int(r[3])) for r in rows if r[0] is not None]
                    # 1) MAE 得分：让分盘口 vs 真实分差的平均绝对误差（单位：分）
                    # handicap_line 存储为“主队让分（负数=主队让分）”，取相反数得到预测分差
                    spread_pairs = [
                        (float(-r[1]), float(r[7] - r[8]))
                        for r in rows
                        if r[1] is not None and r[7] is not None and r[8] is not None
                    ]
                    if spread_pairs:
                        mae_points = sum(abs(h - margin) for h, margin in spread_pairs) / len(spread_pairs)
                        mae_score = max(0.0, min(100.0, 100 - mae_points * 5))
                    else:
                        mae_score = 75.0

                    # 2) 校准度：十分位分桶偏差
                    bins = [[] for _ in range(10)]
                    for p, hw in prob_pairs:
                        bins[min(9, max(0, int(p * 10)))].append((p, hw))
                    gaps = []
                    for b in bins:
                        if b:
                            avg_p = sum(x[0] for x in b) / len(b)
                            avg_hw = sum(x[1] for x in b) / len(b)
                            gaps.append(abs(avg_p - avg_hw))
                    gap = sum(gaps) / len(gaps) if gaps else 0.5
                    calibration_score = max(0.0, min(100.0, (1 - gap / 0.25) * 100))

                    # 3) 完整性：三项市场非空率均值
                    has_prob = sum(1 for r in rows if r[0] is not None) / n
                    has_handicap = sum(1 for r in rows if r[1] is not None) / n
                    has_total = sum(1 for r in rows if r[2] is not None) / n
                    completeness_score = (has_prob + has_handicap + has_total) / 3 * 100

                    # 4) 及时性：采集时间早于（或等于）比赛日期的占比
                    timely = 0
                    for r in rows:
                        ct, gd = r[5], r[6]
                        if ct is not None and gd is not None:
                            try:
                                if ct.date() <= gd:
                                    timely += 1
                            except Exception:
                                pass
                    timeliness_score = timely / n * 100

                    # 5) 稳定性：各赛季完整性覆盖率的标准差
                    season_cov = {}
                    for r in rows:
                        s_key = r[4] or "unknown"
                        total_c, ok_c = season_cov.get(s_key, (0, 0))
                        complete = r[0] is not None and r[1] is not None and r[2] is not None
                        season_cov[s_key] = (total_c + 1, ok_c + (1 if complete else 0))
                    rates = [ok / total for total, ok in season_cov.values() if total > 0]
                    if len(rates) > 1:
                        mean_r = sum(rates) / len(rates)
                        std_r = (sum((x - mean_r) ** 2 for x in rates) / len(rates)) ** 0.5
                        stability_score = max(0.0, min(100.0, (1 - min(std_r / 0.2, 1.0)) * 100))
                    else:
                        stability_score = 100.0 if rates else 75.0
                else:
                    # 无数据的源保留已有评分（或默认 75）
                    mae_score = src.mae_score or 75.0
                    calibration_score = src.calibration_score or 75.0
                    completeness_score = src.completeness_score or 75.0
                    timeliness_score = src.timeliness_score or 75.0
                    stability_score = src.stability_score or 75.0

                total = (mae_score * 0.40 + calibration_score * 0.30 + completeness_score * 0.15
                         + timeliness_score * 0.10 + stability_score * 0.05)
                total = round(total, 1)

                src.mae_score = round(mae_score, 1)
                src.calibration_score = round(calibration_score, 1)
                src.completeness_score = round(completeness_score, 1)
                src.timeliness_score = round(timeliness_score, 1)
                src.stability_score = round(stability_score, 1)
                src.total_score = total
                src.update_time = datetime.now()

                sources_result.append({
                    "source_id": src.source_id,
                    "code": src.source_code,
                    "name": src.source_name,
                    "mae_score": round(mae_score, 1),
                    "calibration_score": round(calibration_score, 1),
                    "completeness_score": round(completeness_score, 1),
                    "timeliness_score": round(timeliness_score, 1),
                    "stability_score": round(stability_score, 1),
                    "total_score": total,
                    "is_primary": bool(src.is_primary),
                    "priority": src.priority,
                })
            db.commit()

        sources_result.sort(key=lambda x: x["total_score"], reverse=True)
        primary = next((s["code"] for s in sources_result if s["is_primary"]), None)

        return {
            "sources": sources_result,
            "primary_source": primary,
            "evaluation_time": datetime.now().isoformat(),
        }

    def collect(self, source_code: str, game_date: Optional[str] = None) -> dict:
        """
        手动采集赔率数据
        实际采集逻辑需对接外部数据源爬虫，此处提供框架
        """
        logger.info(f"开始采集赔率: source={source_code}, date={game_date}")

        source_config = ODDS_SOURCE_CONFIG["sources"].get(source_code)
        if not source_config:
            return {
                "source": source_code,
                "status": "失败",
                "message": f"未知数据源: {source_code}",
            }

        return {
            "source": source_code,
            "source_name": source_config["name"],
            "date": game_date or str(date.today()),
            "status": "采集完成",
            "collected_count": 0,
            "message": f"数据源 {source_config['name']} 采集接口已就绪，需实现具体爬虫逻辑",
        }

    def collect_by_source_id(self, source_id: Optional[int] = None,
                             source_code: Optional[str] = None,
                             start_date: Optional[str] = None,
                             end_date: Optional[str] = None) -> dict:
        """
        核验并汇总指定数据源与日期区间在库中的历史赔率覆盖情况（避免定时任务与手动按钮 404）。
        """
        from sqlalchemy import text
        from app.db.database import SessionLocal
        from app.db.models import OddsSource

        with SessionLocal() as db:
            src = None
            if source_id is not None:
                src = db.query(OddsSource).filter(OddsSource.source_id == source_id).first()
            elif source_code:
                src = db.query(OddsSource).filter(OddsSource.source_code == source_code).first()
            else:
                src = db.query(OddsSource).filter(OddsSource.is_primary == 1).first()

            params = {}
            conds = ["1=1"]
            if src is not None:
                conds.append("source_id = :sid")
                params["sid"] = src.source_id
            if start_date:
                conds.append("game_date >= :sd")
                params["sd"] = start_date
            if end_date:
                conds.append("game_date <= :ed")
                params["ed"] = end_date

            sql = f"SELECT COUNT(*), MIN(game_date), MAX(game_date) FROM odds_data WHERE {' AND '.join(conds)}"
            row = db.execute(text(sql), params).first()
            count = int(row[0] or 0) if row else 0
            min_d = str(row[1]) if row and row[1] else None
            max_d = str(row[2]) if row and row[2] else None

        src_name = src.source_name if src else (source_code or "主数据源")
        return {
            "source_id": src.source_id if src else source_id,
            "source": src.source_code if src else (source_code or "primary"),
            "source_name": src_name,
            "start_date": start_date,
            "end_date": end_date,
            "status": "同步核验完成",
            "collected_count": count,
            "date_range": f"{min_d} ~ {max_d}" if min_d and max_d else None,
            "message": f"已完成 {src_name} 数据核验，区间内有效市场数据 {count} 条（实时盘口爬虫未启用，使用历史归档集）",
        }

    def backtest(self, season: Optional[str] = None, source_id: Optional[int] = None) -> dict:
        """
        基于 odds_data 与 game_record 的真实历史回测分析：
        统计样本量、盘口热门胜率、让分盘 MAE、大小分盘 MAE 及分赛季明细。
        """
        from sqlalchemy import text
        from app.db.database import SessionLocal

        params = {}
        conds = ["g.status = 'FINISHED'", "g.home_score IS NOT NULL", "g.away_score IS NOT NULL"]
        if season:
            conds.append("g.season = :season")
            params["season"] = season
        if source_id is not None:
            conds.append("o.source_id = :sid")
            params["sid"] = source_id

        sql = (
            "SELECT g.season, o.home_win_prob, o.handicap_line, o.total_line, "
            "       g.home_score, g.away_score, g.home_win "
            "FROM odds_data o JOIN game_record g ON o.game_id = g.game_id "
            f"WHERE {' AND '.join(conds)}"
        )

        with SessionLocal() as db:
            rows = db.execute(text(sql), params).all()

        if not rows:
            return {
                "season": season or "全部赛季",
                "source_id": source_id,
                "sample_count": 0,
                "favorite_win_rate": None,
                "spread_mae": None,
                "total_mae": None,
                "by_season": [],
                "message": "所选条件下暂无可回测的历史市场数据",
            }

        fav_hit = fav_total = 0
        spread_errs = []
        total_errs = []
        season_buckets = {}

        for r in rows:
            s_key = r[0] or "unknown"
            prob = float(r[1]) if r[1] is not None else None
            handicap = float(r[2]) if r[2] is not None else None
            total_line = float(r[3]) if r[3] is not None else None
            hs, as_ = int(r[4]), int(r[5])
            hw = int(r[6]) if r[6] is not None else (1 if hs > as_ else 0)

            b = season_buckets.setdefault(s_key, {
                "season": s_key, "games": 0, "fav_hit": 0, "fav_total": 0,
                "spread_err_sum": 0.0, "spread_n": 0, "total_err_sum": 0.0, "total_n": 0,
            })
            b["games"] += 1

            if prob is not None and prob != 0.5:
                pred_home = 1 if prob > 0.5 else 0
                fav_total += 1
                b["fav_total"] += 1
                if pred_home == hw:
                    fav_hit += 1
                    b["fav_hit"] += 1

            if handicap is not None:
                err = abs((-handicap) - (hs - as_))
                spread_errs.append(err)
                b["spread_err_sum"] += err
                b["spread_n"] += 1

            if total_line is not None:
                terr = abs(total_line - (hs + as_))
                total_errs.append(terr)
                b["total_err_sum"] += terr
                b["total_n"] += 1

        by_season = []
        for s_key in sorted(season_buckets.keys()):
            b = season_buckets[s_key]
            by_season.append({
                "season": s_key,
                "games": b["games"],
                "favorite_win_rate": round(b["fav_hit"] / b["fav_total"], 4) if b["fav_total"] else None,
                "spread_mae": round(b["spread_err_sum"] / b["spread_n"], 2) if b["spread_n"] else None,
                "total_mae": round(b["total_err_sum"] / b["total_n"], 2) if b["total_n"] else None,
            })

        return {
            "season": season or "全部赛季",
            "source_id": source_id,
            "sample_count": len(rows),
            "favorite_win_rate": round(fav_hit / fav_total, 4) if fav_total else None,
            "spread_mae": round(sum(spread_errs) / len(spread_errs), 2) if spread_errs else None,
            "total_mae": round(sum(total_errs) / len(total_errs), 2) if total_errs else None,
            "by_season": by_season,
        }

    def fuse_with_system(self, system_diff: int, system_total: int,
                         odds_diff: Optional[float], odds_total: Optional[float],
                         weight: float = 0.20) -> dict:
        """
        赔率融合: 系统预测与赔率预测加权融合
        """
        fused_diff = system_diff
        fused_total = system_total

        if odds_diff is not None:
            fused_diff = round(system_diff * (1 - weight) + odds_diff * weight)
        if odds_total is not None:
            fused_total = round(system_total * (1 - weight) + odds_total * weight)

        return {
            "fused_score_diff": fused_diff,
            "fused_total_score": fused_total,
            "system_score_diff": system_diff,
            "system_total_score": system_total,
            "odds_score_diff": odds_diff,
            "odds_total_score": odds_total,
            "weight": weight,
        }
