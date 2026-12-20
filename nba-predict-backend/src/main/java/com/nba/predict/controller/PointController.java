package com.nba.predict.controller;

import com.nba.predict.common.Result;
import com.nba.predict.common.UserContext;
import com.nba.predict.service.PointService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@Tag(name = "积分接口")
@RestController
@RequestMapping("/points")
@RequiredArgsConstructor
public class PointController {

    private final PointService pointService;

    @Operation(summary = "我的积分汇总")
    @GetMapping("/me")
    public Result<Map<String, Object>> me() {
        return Result.success(pointService.getSummary(UserContext.getUserId()));
    }

    @Operation(summary = "每日签到（+5 分，连续签到天数递增）")
    @PostMapping("/checkin")
    public Result<Map<String, Object>> checkin() {
        return Result.success(pointService.checkin(UserContext.getUserId()));
    }
}
