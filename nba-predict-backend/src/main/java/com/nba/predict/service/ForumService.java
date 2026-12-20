package com.nba.predict.service;

import com.nba.predict.common.PageResult;
import com.nba.predict.dto.ForumCommentRequest;
import com.nba.predict.dto.ForumLikeRequest;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

public interface ForumService {

    PageResult<Map<String, Object>> listPosts(int page, int size, String keyword, boolean includeDeleted);

    Map<String, Object> getPost(Long postId, Long currentUserId);

    Long createPost(Long userId, String title, String content, MultipartFile[] images);

    void deletePost(Long operatorId, boolean operatorAdmin, Long postId);

    Map<String, Object> addComment(Long userId, ForumCommentRequest request);

    void deleteComment(Long operatorId, boolean operatorAdmin, Long commentId);

    Map<String, Object> like(Long userId, ForumLikeRequest request);

    Map<String, Object> unlike(Long userId, ForumLikeRequest request);

    PageResult<Map<String, Object>> myPosts(Long userId, int page, int size);

    List<Map<String, Object>> myComments(Long userId, int limit);
}
