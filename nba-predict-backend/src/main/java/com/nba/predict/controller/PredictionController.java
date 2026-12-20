package com.nba.predict.controller;

import com.nba.predict.common.Result;
import com.nba.predict.common.UserContext;
import com.nba.predict.dto.PredictionSubmitRequest;
import com.nba.predict.entity.UserPrediction;
import com.nba.predict.service.UserPredictionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Tag(name = "用户预测接口")
@RestController
@RequestMapping("/prediction")
@RequiredArgsConstructor
public class PredictionController {

    private final UserPredictionService userPredictionService;

    @Operation(summary = "提交胜负预测（仅未开始比赛，同一场只能提交一次）")
    @PostMapping("/submit")
    public Result<UserPrediction> submit(@RequestBody PredictionSubmitRequest request) {
        return Result.success("提交成功", userPredictionService.submit(UserContext.getUserId(), request));
    }

    @Operation(summary = "我的预测列表")
    @GetMapping("/my")
    public Result<List<Map<String, Object>>> my() {
        return Result.success(userPredictionService.listMy(UserContext.getUserId()));
    }

    @Operation(summary = "我在某场比赛的预测")
    @GetMapping("/game/{gameId}")
    public Result<Map<String, Object>> byGame(@PathVariable Long gameId) {
        return Result.success(userPredictionService.getMyGamePrediction(UserContext.getUserId(), gameId));
    }
}
