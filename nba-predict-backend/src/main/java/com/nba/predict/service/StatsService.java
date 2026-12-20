package com.nba.predict.service;

import java.util.Map;

public interface StatsService {

    /** 模型评估统计（各赛季验证准确率 + 汇总指标） */
    Map<String, Object> modelMetrics();

    /** 个人预测统计：range = 7 | 30 | all */
    Map<String, Object> personalStats(Long userId, String range);

    /** 社区活跃度统计 */
    Map<String, Object> communityStats();
}
