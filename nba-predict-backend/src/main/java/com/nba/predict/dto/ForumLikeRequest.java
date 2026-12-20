package com.nba.predict.dto;

/** 论坛点赞请求：targetType = POST | COMMENT */
public record ForumLikeRequest(String targetType, Long targetId) {
}
