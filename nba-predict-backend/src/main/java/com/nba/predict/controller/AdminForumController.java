package com.nba.predict.controller;

import com.nba.predict.common.PageResult;
import com.nba.predict.common.Result;
import com.nba.predict.common.UserContext;
import com.nba.predict.service.ForumService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Tag(name = "后台论坛管理")
@RestController
@RequestMapping("/admin/forum")
@RequiredArgsConstructor
public class AdminForumController {

    private final ForumService forumService;

    @Operation(summary = "帖子分页（含已逻辑删除）")
    @GetMapping("/posts")
    public Result<PageResult<Map<String, Object>>> posts(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "true") boolean includeDeleted) {
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(size, 1), 100);
        return Result.success(forumService.listPosts(safePage, safeSize, keyword, includeDeleted));
    }

    @Operation(summary = "删除违规帖子（逻辑删除）")
    @DeleteMapping("/post/{postId}")
    public Result<Void> deletePost(@PathVariable Long postId) {
        forumService.deletePost(UserContext.getUserId(), true, postId);
        return Result.success("已删除", null);
    }

    @Operation(summary = "删除违规评论（逻辑删除）")
    @DeleteMapping("/comment/{commentId}")
    public Result<Void> deleteComment(@PathVariable Long commentId) {
        forumService.deleteComment(UserContext.getUserId(), true, commentId);
        return Result.success("已删除", null);
    }
}
