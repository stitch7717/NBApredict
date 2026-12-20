package com.nba.predict.scheduler;

import com.nba.predict.common.cache.RedisCacheService;
import com.nba.predict.service.UserPredictionService;
import com.nba.predict.util.HttpUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

/**
 * 数据采集类任务（球员/球队、对位、赔率）。
 *
 * <p>调度由 Quartz 触发（见 {@code AlgorithmSyncJob}），本类只负责业务动作本身，
 * 锁与执行日志统一交给 {@link TaskRunner}。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DataUpdateTask {

    public static final String TASK_PLAYER_TEAM = "update_player_team_data";
    public static final String TASK_MATCHUP = "update_matchup_data";
    public static final String TASK_ODDS = "update_odds_data";

    private final HttpUtil httpUtil;
    private final TaskRunner taskRunner;
    private final RedisCacheService cacheService;
    private final UserPredictionService userPredictionService;

    /** 每日 03:00：更新球员/球队基础数据（随后顺带结算用户预测，不新增第 6 个 Quartz 任务） */
    public boolean updatePlayerAndTeamData(String triggerType, String owner) {
        return taskRunner.run(TASK_PLAYER_TEAM, "DATA_UPDATE", triggerType, owner, () -> {
            Map<String, Object> request = new HashMap<>();
            request.put("type", "all");
            String response = httpUtil.post("/algorithm/data/update", request);
            // 数据落库后主动失效相关缓存，避免读到旧值
            cacheService.evictByPrefix("team:detail:");
            cacheService.evictByPrefix("game:detail:");
            cacheService.evictByPrefix("battle:record:");
            try {
                Map<String, Object> settled = userPredictionService.settleAll();
                log.info("随数据更新执行用户预测结算: {}", settled);
            } catch (Exception e) {
                // 结算失败不影响数据更新任务本身
                log.warn("用户预测结算失败（不影响数据更新）: {}", e.getMessage());
            }
            return response;
        });
    }

    /** 每日 01:00：更新对位数据 */
    public boolean updateMatchupData(String triggerType, String owner) {
        return taskRunner.run(TASK_MATCHUP, "DATA_UPDATE", triggerType, owner, () -> {
            Map<String, Object> request = new HashMap<>();
            request.put("type", "matchup");
            String response = httpUtil.post("/algorithm/data/update", request);
            cacheService.evictByPrefix("battle:record:");
            return response;
        });
    }

    /** 每 30 分钟：更新实时赔率 */
    public boolean updateOddsData(String triggerType, String owner) {
        return taskRunner.run(TASK_ODDS, "ODDS_UPDATE", triggerType, owner, () -> {
            Map<String, Object> request = new HashMap<>();
            request.put("type", "odds");
            return httpUtil.post("/algorithm/odds/collect", request);
        });
    }
}
