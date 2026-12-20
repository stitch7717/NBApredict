package com.nba.predict.dto;

/** 用户提交胜负预测：pick = HOME | AWAY */
public record PredictionSubmitRequest(Long gameId, String pick) {
}
