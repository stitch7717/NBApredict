package com.nba.predict.controller;

import com.nba.predict.common.Result;
import com.nba.predict.service.UserPredictionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@Tag(name = "后台用户预测结算")
@RestController
@RequestMapping("/admin/prediction")
@RequiredArgsConstructor
public class AdminPredictionController {

    private final UserPredictionService userPredictionService;

    @Operation(summary = "手动触发用户预测结算（与每日 03:00 数据更新任务内的结算逻辑相同）")
    @PostMapping("/settle")
    public Result<Map<String, Object>> settle() {
        return Result.success("结算完成", userPredictionService.settleAll());
    }
}
