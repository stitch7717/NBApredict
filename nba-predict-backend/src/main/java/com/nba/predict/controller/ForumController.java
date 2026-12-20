package com.nba.predict.controller;

import com.nba.predict.common.PageResult;
import com.nba.predict.common.Result;
import com.nba.predict.common.UserContext;
import com.nba.predict.dto.ForumCommentRequest;
import com.nba.predict.dto.ForumLikeRequest;
import com.nba.predict.service.ForumService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@Tag(name = "论坛接口")
@RestController
@RequestMapping("/forum")
@RequiredArgsConstructor
public class ForumController {

    private final ForumService forumService;

    @Operation(summary = "帖子列表")
    @GetMapping("/posts")
    public Result<PageResult<Map<String, Object>>> listPosts(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String keyword) {
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(size, 1), 100);
        return Result.success(forumService.listPosts(safePage, safeSize, keyword, false));
    }

    @Operation(summary = "帖子详情（含评论树）")
    @GetMapping("/post/{postId}")
    public Result<Map<String, Object>> getPost(@PathVariable Long postId) {
        return Result.success(forumService.getPost(postId, UserContext.getUserId()));
    }

    @Operation(summary = "发布帖子（multipart：title、content、images[]）")
    @PostMapping("/post")
    public Result<Map<String, Object>> createPost(
            @RequestParam String title,
            @RequestParam String content,
            @RequestParam(value = "images", required = false) MultipartFile[] images) {
        Long postId = forumService.createPost(UserContext.getUserId(), title, content, images);
        return Result.success("发布成功", Map.of("postId", postId));
    }

    @Operation(summary = "删除帖子（作者或管理员）")
    @DeleteMapping("/post/{postId}")
    public Result<Void> deletePost(@PathVariable Long postId) {
        forumService.deletePost(UserContext.getUserId(), UserContext.isAdmin(), postId);
        return Result.success();
    }

    @Operation(summary = "发表评论 / 二级回复")
    @PostMapping("/comment")
    public Result<Map<String, Object>> addComment(@RequestBody ForumCommentRequest request) {
        return Result.success("评论成功", forumService.addComment(UserContext.getUserId(), request));
    }

    @Operation(summary = "删除评论（作者或管理员）")
    @DeleteMapping("/comment/{commentId}")
    public Result<Void> deleteComment(@PathVariable Long commentId) {
        forumService.deleteComment(UserContext.getUserId(), UserContext.isAdmin(), commentId);
        return Result.success();
    }

    @Operation(summary = "点赞（幂等，重复点赞不重复计数）")
    @PostMapping("/like")
    public Result<Map<String, Object>> like(@RequestBody ForumLikeRequest request) {
        return Result.success(forumService.like(UserContext.getUserId(), request));
    }

    @Operation(summary = "取消点赞")
    @DeleteMapping("/like")
    public Result<Map<String, Object>> unlike(@RequestParam String targetType, @RequestParam Long targetId) {
        return Result.success(forumService.unlike(UserContext.getUserId(), new ForumLikeRequest(targetType, targetId)));
    }

    @Operation(summary = "我的发帖")
    @GetMapping("/my-posts")
    public Result<PageResult<Map<String, Object>>> myPosts(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(size, 1), 100);
        return Result.success(forumService.myPosts(UserContext.getUserId(), safePage, safeSize));
    }

    @Operation(summary = "我的评论")
    @GetMapping("/my-comments")
    public Result<List<Map<String, Object>>> myComments(@RequestParam(defaultValue = "20") int limit) {
        return Result.success(forumService.myComments(UserContext.getUserId(), limit));
    }
}
