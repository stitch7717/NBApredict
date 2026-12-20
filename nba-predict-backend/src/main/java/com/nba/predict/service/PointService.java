package com.nba.predict.service;

import java.util.List;
import java.util.Map;

public interface PointService {

    /** 当前用户积分汇总 */
    Map<String, Object> getSummary(Long userId);

    /** 每日签到（+5 分，连续签到天数递增；当天重复签到拒绝） */
    Map<String, Object> checkin(Long userId);

    /** 积分榜（按当前积分降序） */
    List<Map<String, Object>> leaderboardPoints(int limit);

    /** 命中率榜（至少完成 5 场预测，按命中率降序，同时显示场次） */
    List<Map<String, Object>> leaderboardAccuracy(int limit);
}
