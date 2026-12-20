package com.nba.predict.dto;

/** 论坛评论 / 二级回复请求 */
public record ForumCommentRequest(Long postId, String content, Long parentId) {
}
