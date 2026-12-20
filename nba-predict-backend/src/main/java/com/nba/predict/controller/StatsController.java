package com.nba.predict.controller;

import com.nba.predict.common.Result;
import com.nba.predict.common.UserContext;
import com.nba.predict.service.StatsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@Tag(name = "统计分析接口")
@RestController
@RequestMapping("/stats")
@RequiredArgsConstructor
public class StatsController {

    private final StatsService statsService;

    @Operation(summary = "模型评估统计（各赛季验证准确率与汇总指标）")
    @GetMapping("/model")
    public Result<Map<String, Object>> model() {
        return Result.success(statsService.modelMetrics());
    }

    @Operation(summary = "个人预测统计：range = 7 | 30 | all")
    @GetMapping("/personal")
    public Result<Map<String, Object>> personal(@RequestParam(defaultValue = "all") String range) {
        return Result.success(statsService.personalStats(UserContext.getUserId(), range));
    }

    @Operation(summary = "社区活跃度统计")
    @GetMapping("/community")
    public Result<Map<String, Object>> community() {
        return Result.success(statsService.communityStats());
    }
}
