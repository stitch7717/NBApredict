package com.nba.predict.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nba.predict.common.PageResult;
import com.nba.predict.common.ResultCode;
import com.nba.predict.dto.ForumCommentRequest;
import com.nba.predict.dto.ForumLikeRequest;
import com.nba.predict.entity.ForumComment;
import com.nba.predict.entity.ForumLike;
import com.nba.predict.entity.ForumPost;
import com.nba.predict.entity.User;
import com.nba.predict.exception.BusinessException;
import com.nba.predict.mapper.ForumCommentMapper;
import com.nba.predict.mapper.ForumLikeMapper;
import com.nba.predict.mapper.ForumPostMapper;
import com.nba.predict.mapper.UserMapper;
import com.nba.predict.service.FileStorageService;
import com.nba.predict.service.ForumService;
import com.nba.predict.util.SensitiveWordFilter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ForumServiceImpl implements ForumService {

    private static final String TARGET_POST = "POST";
    private static final String TARGET_COMMENT = "COMMENT";
    private static final int MAX_TITLE_LEN = 200;
    private static final int MAX_CONTENT_LEN = 10000;
    private static final int MAX_IMAGES = 9;
    private static final int EXCERPT_LEN = 120;

    private final ForumPostMapper postMapper;
    private final ForumCommentMapper commentMapper;
    private final ForumLikeMapper likeMapper;
    private final UserMapper userMapper;
    private final FileStorageService fileStorageService;
    private final SensitiveWordFilter sensitiveWordFilter;
    private final ObjectMapper objectMapper;

    @Override
    public PageResult<Map<String, Object>> listPosts(int page, int size, String keyword, boolean includeDeleted) {
        LambdaQueryWrapper<ForumPost> wrapper = new LambdaQueryWrapper<>();
        if (!includeDeleted) {
            wrapper.eq(ForumPost::getIsDeleted, 0);
        }
        if (StringUtils.hasText(keyword)) {
            String kw = keyword.trim();
            wrapper.and(w -> w.like(ForumPost::getTitle, kw).or().like(ForumPost::getContent, kw));
        }
        wrapper.orderByDesc(ForumPost::getCreateTime);
        Page<ForumPost> result = postMapper.selectPage(new Page<>(page, size), wrapper);
        List<Map<String, Object>> records = toPostMaps(result.getRecords(), false);
        return PageResult.of(result.getTotal(), page, size, records);
    }

    @Override
    public Map<String, Object> getPost(Long postId, Long currentUserId) {
        ForumPost post = requirePost(postId);
        post.setViewCount(safe(post.getViewCount()) + 1);
        postMapper.updateById(post);

        Map<String, Object> postMap = toPostMaps(List.of(post), true).get(0);

        List<ForumComment> comments = commentMapper.selectList(
                new LambdaQueryWrapper<ForumComment>()
                        .eq(ForumComment::getPostId, postId)
                        .eq(ForumComment::getIsDeleted, 0)
                        .orderByAsc(ForumComment::getCreateTime));
        Map<Long, User> users = loadUsers(comments.stream().map(ForumComment::getUserId).collect(Collectors.toSet()));
        Set<Long> likedCommentIds = loadLikedCommentIds(currentUserId, comments);

        Map<Long, Map<String, Object>> byId = new LinkedHashMap<>();
        List<Map<String, Object>> roots = new ArrayList<>();
        for (ForumComment c : comments) {
            Map<String, Object> m = toCommentMap(c, users.get(c.getUserId()));
            m.put("liked", likedCommentIds.contains(c.getCommentId()));
            m.put("replies", new ArrayList<Map<String, Object>>());
            byId.put(c.getCommentId(), m);
        }
        for (ForumComment c : comments) {
            Map<String, Object> m = byId.get(c.getCommentId());
            if (c.getParentId() == null || !byId.containsKey(c.getParentId())) {
                roots.add(m);
            } else {
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> replies = (List<Map<String, Object>>) byId.get(c.getParentId()).get("replies");
                replies.add(m);
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("post", postMap);
        result.put("liked", isLiked(currentUserId, TARGET_POST, postId));
        result.put("comments", roots);
        return result;
    }

    @Override
    public Long createPost(Long userId, String title, String content, MultipartFile[] images) {
        if (userId == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "请先登录");
        }
        String t = title == null ? "" : title.trim();
        String c = content == null ? "" : content.trim();
        if (t.isEmpty() || c.isEmpty()) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "标题和正文不能为空");
        }
        if (t.length() > MAX_TITLE_LEN) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "标题不能超过 200 个字符");
        }
        if (c.length() > MAX_CONTENT_LEN) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "正文不能超过 10000 个字符");
        }
        sensitiveWordFilter.check(t, c);

        List<String> urls = new ArrayList<>();
        if (images != null) {
            if (images.length > MAX_IMAGES) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "最多上传 9 张图片");
            }
            for (MultipartFile image : images) {
                if (image != null && !image.isEmpty()) {
                    urls.add(fileStorageService.storeImage(image, "forum"));
                }
            }
        }

        ForumPost post = new ForumPost();
        post.setUserId(userId);
        post.setTitle(t);
        post.setContent(c);
        post.setImageUrls(writeJson(urls));
        post.setViewCount(0);
        post.setLikeCount(0);
        post.setCommentCount(0);
        post.setCreateTime(LocalDateTime.now());
        post.setIsDeleted(0);
        postMapper.insert(post);
        log.info("新增论坛帖子: postId={}, userId={}, images={}", post.getPostId(), userId, urls.size());
        return post.getPostId();
    }

    @Override
    public void deletePost(Long operatorId, boolean operatorAdmin, Long postId) {
        ForumPost post = requirePost(postId);
        if (!operatorAdmin && !post.getUserId().equals(operatorId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无权删除他人帖子");
        }
        post.setIsDeleted(1);
        postMapper.updateById(post);
    }

    @Override
    public Map<String, Object> addComment(Long userId, ForumCommentRequest request) {
        if (userId == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "请先登录");
        }
        if (request == null || request.postId() == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "帖子ID不能为空");
        }
        String content = request.content() == null ? "" : request.content().trim();
        if (content.isEmpty()) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "评论内容不能为空");
        }
        if (content.length() > 2000) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "评论不能超过 2000 个字符");
        }
        sensitiveWordFilter.check(content);

        ForumPost post = requirePost(request.postId());

        Long parentId = null;
        if (request.parentId() != null) {
            ForumComment parent = commentMapper.selectById(request.parentId());
            if (parent == null || safe(parent.getIsDeleted()) == 1 || !post.getPostId().equals(parent.getPostId())) {
                throw new BusinessException(ResultCode.FORUM_COMMENT_NOT_FOUND, "回复的评论不存在");
            }
            // 只保留两级：回复“回复”时挂到它的一级评论下
            parentId = parent.getParentId() != null ? parent.getParentId() : parent.getCommentId();
        }

        ForumComment comment = new ForumComment();
        comment.setPostId(post.getPostId());
        comment.setUserId(userId);
        comment.setParentId(parentId);
        comment.setContent(content);
        comment.setLikeCount(0);
        comment.setCreateTime(LocalDateTime.now());
        comment.setIsDeleted(0);
        commentMapper.insert(comment);

        post.setCommentCount(safe(post.getCommentCount()) + 1);
        postMapper.updateById(post);

        User user = userMapper.selectById(userId);
        return toCommentMap(comment, user);
    }

    @Override
    public void deleteComment(Long operatorId, boolean operatorAdmin, Long commentId) {
        ForumComment comment = commentMapper.selectById(commentId);
        if (comment == null || safe(comment.getIsDeleted()) == 1) {
            throw new BusinessException(ResultCode.FORUM_COMMENT_NOT_FOUND);
        }
        if (!operatorAdmin && !comment.getUserId().equals(operatorId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无权删除他人评论");
        }
        comment.setIsDeleted(1);
        commentMapper.updateById(comment);

        // 删除一级评论时，其下二级回复一并逻辑删除
        if (comment.getParentId() == null) {
            List<ForumComment> replies = commentMapper.selectList(
                    new LambdaQueryWrapper<ForumComment>()
                            .eq(ForumComment::getParentId, comment.getCommentId())
                            .eq(ForumComment::getIsDeleted, 0));
            for (ForumComment reply : replies) {
                reply.setIsDeleted(1);
                commentMapper.updateById(reply);
            }
        }
        recountComments(comment.getPostId());
    }

    @Override
    public Map<String, Object> like(Long userId, ForumLikeRequest request) {
        if (userId == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "请先登录");
        }
        String targetType = normalizeTargetType(request);
        Long targetId = request.targetId();
        if (targetId == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "点赞目标不能为空");
        }
        int currentCount = validateLikeTarget(targetType, targetId);

        ForumLike existing = likeMapper.selectOne(new LambdaQueryWrapper<ForumLike>()
                .eq(ForumLike::getUserId, userId)
                .eq(ForumLike::getTargetType, targetType)
                .eq(ForumLike::getTargetId, targetId));
        if (existing != null) {
            // 幂等：重复点赞不重复计数
            return likeResult(true, currentCount);
        }

        ForumLike like = new ForumLike();
        like.setUserId(userId);
        like.setTargetType(targetType);
        like.setTargetId(targetId);
        like.setCreateTime(LocalDateTime.now());
        try {
            likeMapper.insert(like);
        } catch (DuplicateKeyException e) {
            // 并发重复点赞：唯一约束兜底，不重复计数
            return likeResult(true, currentCount);
        }
        int newCount = updateLikeCount(targetType, targetId, 1);
        return likeResult(true, newCount);
    }

    @Override
    public Map<String, Object> unlike(Long userId, ForumLikeRequest request) {
        if (userId == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "请先登录");
        }
        String targetType = normalizeTargetType(request);
        Long targetId = request.targetId();
        if (targetId == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "点赞目标不能为空");
        }
        int currentCount = validateLikeTarget(targetType, targetId);

        int deleted = likeMapper.delete(new LambdaQueryWrapper<ForumLike>()
                .eq(ForumLike::getUserId, userId)
                .eq(ForumLike::getTargetType, targetType)
                .eq(ForumLike::getTargetId, targetId));
        if (deleted > 0) {
            currentCount = updateLikeCount(targetType, targetId, -1);
        }
        return likeResult(false, currentCount);
    }

    @Override
    public PageResult<Map<String, Object>> myPosts(Long userId, int page, int size) {
        Page<ForumPost> result = postMapper.selectPage(new Page<>(page, size),
                new LambdaQueryWrapper<ForumPost>()
                        .eq(ForumPost::getUserId, userId)
                        .eq(ForumPost::getIsDeleted, 0)
                        .orderByDesc(ForumPost::getCreateTime));
        return PageResult.of(result.getTotal(), page, size, toPostMaps(result.getRecords(), false));
    }

    @Override
    public List<Map<String, Object>> myComments(Long userId, int limit) {
        int safeLimit = Math.min(Math.max(limit, 1), 100);
        List<ForumComment> comments = commentMapper.selectList(
                new LambdaQueryWrapper<ForumComment>()
                        .eq(ForumComment::getUserId, userId)
                        .eq(ForumComment::getIsDeleted, 0)
                        .orderByDesc(ForumComment::getCreateTime)
                        .last("LIMIT " + safeLimit));
        Map<Long, User> users = loadUsers(Set.of(userId));
        return comments.stream().map(c -> toCommentMap(c, users.get(c.getUserId()))).collect(Collectors.toList());
    }

    // ---------------- 内部辅助 ----------------

    private ForumPost requirePost(Long postId) {
        if (postId == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "帖子ID不能为空");
        }
        ForumPost post = postMapper.selectById(postId);
        if (post == null || safe(post.getIsDeleted()) == 1) {
            throw new BusinessException(ResultCode.FORUM_POST_NOT_FOUND);
        }
        return post;
    }

    private String normalizeTargetType(ForumLikeRequest request) {
        if (request == null || request.targetType() == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "点赞类型不能为空");
        }
        String type = request.targetType().trim().toUpperCase();
        if (!TARGET_POST.equals(type) && !TARGET_COMMENT.equals(type)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "点赞类型只能是 POST 或 COMMENT");
        }
        return type;
    }

    private int validateLikeTarget(String targetType, Long targetId) {
        if (TARGET_POST.equals(targetType)) {
            ForumPost post = requirePost(targetId);
            return safe(post.getLikeCount());
        }
        ForumComment comment = commentMapper.selectById(targetId);
        if (comment == null || safe(comment.getIsDeleted()) == 1) {
            throw new BusinessException(ResultCode.FORUM_COMMENT_NOT_FOUND);
        }
        return safe(comment.getLikeCount());
    }

    private int updateLikeCount(String targetType, Long targetId, int delta) {
        if (TARGET_POST.equals(targetType)) {
            ForumPost post = postMapper.selectById(targetId);
            int count = Math.max(0, safe(post.getLikeCount()) + delta);
            post.setLikeCount(count);
            postMapper.updateById(post);
            return count;
        }
        ForumComment comment = commentMapper.selectById(targetId);
        int count = Math.max(0, safe(comment.getLikeCount()) + delta);
        comment.setLikeCount(count);
        commentMapper.updateById(comment);
        return count;
    }

    private Map<String, Object> likeResult(boolean liked, int likeCount) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("liked", liked);
        map.put("likeCount", likeCount);
        return map;
    }

    private boolean isLiked(Long userId, String targetType, Long targetId) {
        if (userId == null) {
            return false;
        }
        Long count = likeMapper.selectCount(new LambdaQueryWrapper<ForumLike>()
                .eq(ForumLike::getUserId, userId)
                .eq(ForumLike::getTargetType, targetType)
                .eq(ForumLike::getTargetId, targetId));
        return count != null && count > 0;
    }

    private Set<Long> loadLikedCommentIds(Long userId, List<ForumComment> comments) {
        if (userId == null || comments.isEmpty()) {
            return Collections.emptySet();
        }
        List<Long> ids = comments.stream().map(ForumComment::getCommentId).collect(Collectors.toList());
        List<ForumLike> likes = likeMapper.selectList(new LambdaQueryWrapper<ForumLike>()
                .eq(ForumLike::getUserId, userId)
                .eq(ForumLike::getTargetType, TARGET_COMMENT)
                .in(ForumLike::getTargetId, ids));
        return likes.stream().map(ForumLike::getTargetId).collect(Collectors.toSet());
    }

    private Map<Long, User> loadUsers(Set<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return new HashMap<>();
        }
        return userMapper.selectBatchIds(userIds).stream()
                .collect(Collectors.toMap(User::getUserId, u -> u, (a, b) -> a));
    }

    private List<Map<String, Object>> toPostMaps(List<ForumPost> posts, boolean withContent) {
        if (posts == null || posts.isEmpty()) {
            return new ArrayList<>();
        }
        Map<Long, User> users = loadUsers(posts.stream().map(ForumPost::getUserId).collect(Collectors.toSet()));
        List<Map<String, Object>> list = new ArrayList<>();
        for (ForumPost post : posts) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("postId", post.getPostId());
            m.put("userId", post.getUserId());
            m.put("title", post.getTitle());
            String content = post.getContent() == null ? "" : post.getContent();
            m.put("content", content);
            if (!withContent && content.length() > EXCERPT_LEN) {
                m.put("excerpt", content.substring(0, EXCERPT_LEN) + "...");
            } else {
                m.put("excerpt", content);
            }
            m.put("images", parseImages(post.getImageUrls()));
            m.put("viewCount", safe(post.getViewCount()));
            m.put("likeCount", safe(post.getLikeCount()));
            m.put("commentCount", safe(post.getCommentCount()));
            m.put("createTime", post.getCreateTime());
            m.put("isDeleted", safe(post.getIsDeleted()));
            User author = users.get(post.getUserId());
            m.put("authorName", author == null ? "未知用户" : (StringUtils.hasText(author.getNickname()) ? author.getNickname() : author.getUsername()));
            m.put("authorAvatar", author == null ? null : author.getAvatar());
            list.add(m);
        }
        return list;
    }

    private Map<String, Object> toCommentMap(ForumComment c, User author) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("commentId", c.getCommentId());
        m.put("postId", c.getPostId());
        m.put("userId", c.getUserId());
        m.put("parentId", c.getParentId());
        m.put("content", c.getContent());
        m.put("likeCount", safe(c.getLikeCount()));
        m.put("createTime", c.getCreateTime());
        m.put("authorName", author == null ? "未知用户" : (StringUtils.hasText(author.getNickname()) ? author.getNickname() : author.getUsername()));
        m.put("authorAvatar", author == null ? null : author.getAvatar());
        return m;
    }

    private void recountComments(Long postId) {
        Long count = commentMapper.selectCount(new LambdaQueryWrapper<ForumComment>()
                .eq(ForumComment::getPostId, postId)
                .eq(ForumComment::getIsDeleted, 0));
        ForumPost post = postMapper.selectById(postId);
        if (post != null) {
            post.setCommentCount(count == null ? 0 : count.intValue());
            postMapper.updateById(post);
        }
    }

    private List<String> parseImages(String json) {
        if (!StringUtils.hasText(json)) {
            return new ArrayList<>();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<String>>() {});
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    private String writeJson(List<String> urls) {
        try {
            return objectMapper.writeValueAsString(urls == null ? Collections.emptyList() : urls);
        } catch (Exception e) {
            return "[]";
        }
    }

    private int safe(Integer v) {
        return v == null ? 0 : v;
    }
}
