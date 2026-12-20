package com.nba.predict.controller;

import com.nba.predict.common.Result;
import com.nba.predict.service.PointService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@Tag(name = "排行榜接口")
@RestController
@RequestMapping("/leaderboard")
@RequiredArgsConstructor
public class LeaderboardController {

    private final PointService pointService;

    @Operation(summary = "积分榜")
    @GetMapping("/points")
    public Result<List<Map<String, Object>>> points(@RequestParam(defaultValue = "100") int limit) {
        return Result.success(pointService.leaderboardPoints(limit));
    }

    @Operation(summary = "命中率榜（至少 5 场，显示预测场次）")
    @GetMapping("/accuracy")
    public Result<List<Map<String, Object>>> accuracy(@RequestParam(defaultValue = "100") int limit) {
        return Result.success(pointService.leaderboardAccuracy(limit));
    }
}
