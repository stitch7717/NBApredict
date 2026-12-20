package com.nba.predict.service;

import com.nba.predict.dto.PredictionSubmitRequest;
import com.nba.predict.entity.UserPrediction;

import java.util.List;
import java.util.Map;

public interface UserPredictionService {

    /** 提交胜负预测（仅未开始比赛，同一用户同一场只能提交一次） */
    UserPrediction submit(Long userId, PredictionSubmitRequest request);

    /** 我的预测列表（含比赛信息） */
    List<Map<String, Object>> listMy(Long userId);

    /** 我在某场比赛的预测（无则返回 null） */
    Map<String, Object> getMyGamePrediction(Long userId, Long gameId);

    /** 批量结算所有已结束比赛的 PENDING 预测，返回结算统计 */
    Map<String, Object> settleAll();
}
