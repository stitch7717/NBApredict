package com.nba.predict.dto;

/** 管理员球队维护（新增 / 修正基础数据） */
public record TeamSaveRequest(
        Long teamId,
        String nbaId,
        String teamName,
        String teamNameEn,
        String abbreviation,
        String conference,
        String division,
        String city,
        String arena,
        String defenseType,
        String offenseType,
        String strengthLevel,
        Integer status
) {
}
