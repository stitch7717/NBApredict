package com.nba.predict.controller;

import com.nba.predict.common.Result;
import com.nba.predict.common.UserContext;
import com.nba.predict.dto.RatingRequest;
import com.nba.predict.service.PlayerRatingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Tag(name = "球员评分接口")
@RestController
@RequestMapping("/rating")
@RequiredArgsConstructor
public class PlayerRatingController {

    private final PlayerRatingService playerRatingService;

    @Operation(summary = "提交球员评分（0.5~5.0 星，可选半星；重复评分更新原记录）")
    @PostMapping("/submit")
    public Result<Map<String, Object>> submit(@RequestBody RatingRequest request) {
        return Result.success("评分成功", playerRatingService.submit(UserContext.getUserId(), request));
    }

    @Operation(summary = "某场比赛的球员评分与 MVP")
    @GetMapping("/game/{gameId}")
    public Result<Map<String, Object>> byGame(@PathVariable Long gameId) {
        return Result.success(playerRatingService.getGameRatings(gameId, UserContext.getUserId()));
    }
}
