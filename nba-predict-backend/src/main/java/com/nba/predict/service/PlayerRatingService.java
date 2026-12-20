package com.nba.predict.service;

import com.nba.predict.dto.RatingRequest;

import java.util.Map;

public interface PlayerRatingService {

    /** 提交球员评分（仅已结束比赛；同一用户同一场同一球员重复评分视为更新） */
    Map<String, Object> submit(Long userId, RatingRequest request);

    /** 某场比赛的球员评分（含均分与全场 / 队内 MVP） */
    Map<String, Object> getGameRatings(Long gameId, Long currentUserId);
}
