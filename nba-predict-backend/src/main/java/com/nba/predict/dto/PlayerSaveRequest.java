package com.nba.predict.dto;

/** 管理员球员维护（新增 / 修正基础数据） */
public record PlayerSaveRequest(
        Long playerId,
        String nbaId,
        String playerName,
        String playerNameEn,
        String position,
        Integer jerseyNumber,
        Long teamId,
        Integer age,
        Double height,
        Double weight,
        Integer experience,
        Integer status
) {
}
