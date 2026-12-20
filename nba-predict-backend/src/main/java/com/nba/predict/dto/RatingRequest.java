package com.nba.predict.dto;

/** 球员评分请求：stars 0.5~5.0，步长 0.5 */
public record RatingRequest(Long gameId, Long playerId, Double stars) {
}
