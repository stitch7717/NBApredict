package com.nba.predict.service;

import java.util.List;
import java.util.Map;

public interface UserCenterService {

    /** 个人中心：资料 + 积分汇总 + 我的预测/关注/发帖统计 */
    Map<String, Object> getProfile(Long userId);

    /** 我的关注球队 */
    List<Map<String, Object>> listFavorites(Long userId);

    /** 关注球队 */
    void addFavorite(Long userId, Long teamId);

    /** 取消关注 */
    void removeFavorite(Long userId, Long teamId);
}
