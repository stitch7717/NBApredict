package com.nba.predict.controller;

import com.nba.predict.common.Result;
import com.nba.predict.dto.PlayerSaveRequest;
import com.nba.predict.dto.TeamSaveRequest;
import com.nba.predict.service.AdminService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@Tag(name = "后台数据维护")
@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminDataController {

    private final AdminService adminService;

    @Operation(summary = "新增 / 修正球队基础数据")
    @PostMapping("/team/save")
    public Result<Map<String, Object>> saveTeam(@RequestBody TeamSaveRequest request) {
        Long teamId = adminService.saveTeam(request);
        return Result.success("保存成功", Map.of("teamId", teamId));
    }

    @Operation(summary = "新增 / 修正球员基础数据")
    @PostMapping("/player/save")
    public Result<Map<String, Object>> savePlayer(@RequestBody PlayerSaveRequest request) {
        Long playerId = adminService.savePlayer(request);
        return Result.success("保存成功", Map.of("playerId", playerId));
    }
}
