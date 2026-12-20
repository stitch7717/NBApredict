package com.nba.predict.controller;

import com.nba.predict.common.PageResult;
import com.nba.predict.common.Result;
import com.nba.predict.service.AdminService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Tag(name = "后台评分管理")
@RestController
@RequestMapping("/admin/rating")
@RequiredArgsConstructor
public class AdminRatingController {

    private final AdminService adminService;

    @Operation(summary = "评分分页")
    @GetMapping("/list")
    public Result<PageResult<Map<String, Object>>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) Long gameId) {
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(size, 1), 100);
        return Result.success(adminService.listRatings(safePage, safeSize, gameId));
    }

    @Operation(summary = "删除异常评分")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        adminService.deleteRating(id);
        return Result.success("已删除", null);
    }
}
