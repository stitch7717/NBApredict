package com.nba.predict.controller;

import com.nba.predict.common.PageResult;
import com.nba.predict.common.Result;
import com.nba.predict.service.AdminService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Tag(name = "后台积分记录管理")
@RestController
@RequestMapping("/admin/point-log")
@RequiredArgsConstructor
public class AdminPointLogController {

    private final AdminService adminService;

    @Operation(summary = "积分流水分页")
    @GetMapping("/list")
    public Result<PageResult<Map<String, Object>>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) Long userId) {
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(size, 1), 100);
        return Result.success(adminService.listPointLogs(safePage, safeSize, userId));
    }

    @Operation(summary = "删除异常流水并同步修正积分汇总（仅支持删除，不提供修改）")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        adminService.deletePointLog(id);
        return Result.success("已删除并同步汇总", null);
    }
}
