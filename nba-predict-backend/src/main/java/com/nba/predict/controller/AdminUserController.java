package com.nba.predict.controller;

import com.nba.predict.common.PageResult;
import com.nba.predict.common.Result;
import com.nba.predict.common.UserContext;
import com.nba.predict.dto.ResetPasswordRequest;
import com.nba.predict.dto.UserStatusRequest;
import com.nba.predict.entity.User;
import com.nba.predict.service.AdminService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@Tag(name = "后台用户管理")
@RestController
@RequestMapping("/admin/user")
@RequiredArgsConstructor
public class AdminUserController {

    private final AdminService adminService;

    @Operation(summary = "用户分页搜索")
    @GetMapping("/list")
    public Result<PageResult<User>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String keyword) {
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(size, 1), 100);
        return Result.success(adminService.listUsers(safePage, safeSize, keyword));
    }

    @Operation(summary = "禁用 / 启用账号")
    @PostMapping("/status")
    public Result<Void> status(@RequestBody UserStatusRequest request) {
        adminService.updateUserStatus(UserContext.getUserId(), request);
        return Result.success("状态已更新", null);
    }

    @Operation(summary = "重置用户密码")
    @PostMapping("/reset-password")
    public Result<Void> resetPassword(@RequestBody ResetPasswordRequest request) {
        adminService.resetPassword(UserContext.getUserId(), request);
        return Result.success("密码已重置", null);
    }
}
