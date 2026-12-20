package com.nba.predict.controller;

import com.nba.predict.common.Result;
import com.nba.predict.common.UserContext;
import com.nba.predict.dto.FavoriteRequest;
import com.nba.predict.service.UserCenterService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Tag(name = "个人中心接口")
@RestController
@RequestMapping("/user")
@RequiredArgsConstructor
public class UserController {

    private final UserCenterService userCenterService;

    @Operation(summary = "个人中心资料与统计")
    @GetMapping("/profile")
    public Result<Map<String, Object>> profile() {
        return Result.success(userCenterService.getProfile(UserContext.getUserId()));
    }

    @Operation(summary = "我的关注球队")
    @GetMapping("/favorites")
    public Result<List<Map<String, Object>>> favorites() {
        return Result.success(userCenterService.listFavorites(UserContext.getUserId()));
    }

    @Operation(summary = "关注球队")
    @PostMapping("/favorite")
    public Result<Void> addFavorite(@RequestBody FavoriteRequest request) {
        userCenterService.addFavorite(UserContext.getUserId(), request.teamId());
        return Result.success();
    }

    @Operation(summary = "取消关注球队")
    @DeleteMapping("/favorite/{teamId}")
    public Result<Void> removeFavorite(@PathVariable Long teamId) {
        userCenterService.removeFavorite(UserContext.getUserId(), teamId);
        return Result.success();
    }
}
