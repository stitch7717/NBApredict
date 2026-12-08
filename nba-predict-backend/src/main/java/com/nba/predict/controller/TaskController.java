package com.nba.predict.controller;

import com.nba.predict.common.PageResult;
import com.nba.predict.common.Result;
import com.nba.predict.entity.ScheduleTaskLog;
import com.nba.predict.service.QuartzTaskService;
import com.nba.predict.service.TaskLogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 定时任务接口：执行日志 + Quartz 任务运维（查看 / 暂停 / 恢复 / 立即触发 / 改 cron）。
 */
@Tag(name = "定时任务接口")
@RestController
@RequestMapping("/task")
@RequiredArgsConstructor
public class TaskController {

    private final TaskLogService taskLogService;
    private final QuartzTaskService quartzTaskService;

    @Operation(summary = "任务执行日志")
    @GetMapping("/log")
    public Result<PageResult<ScheduleTaskLog>> listLogs(
            @Min(1) @RequestParam(defaultValue = "1") int page,
            @Min(1) @Max(100) @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String taskName,
            @RequestParam(required = false) String status) {
        var result = taskLogService.listLogs(page, size, taskName, status);
        return Result.success(PageResult.of(result.getTotal(), page, size, result.getRecords()));
    }

    @Operation(summary = "数据新鲜度与任务状态汇总")
    @GetMapping("/status")
    public Result<Map<String, Object>> status() {
        return Result.success(taskLogService.statusSummary());
    }

    @Operation(summary = "Quartz 任务列表（含 cron、下次触发时间、触发器状态、是否被业务锁占用）")
    @GetMapping("/jobs")
    public Result<List<Map<String, Object>>> jobs() {
        return Result.success(quartzTaskService.listJobs());
    }

    @Operation(summary = "单个任务详情")
    @GetMapping("/jobs/{taskName}")
    public Result<Map<String, Object>> jobDetail(@PathVariable String taskName) {
        Map<String, Object> detail = quartzTaskService.detail(taskName);
        if (detail == null) {
            return Result.error(404, "任务不存在: " + taskName);
        }
        return Result.success(detail);
    }

    @Operation(summary = "立即触发一次任务（与定时触发共用锁与日志链路）")
    @PostMapping("/trigger/{taskName}")
    public Result<String> trigger(@PathVariable String taskName) {
        boolean ok = quartzTaskService.triggerNow(taskName);
        return ok ? Result.success("任务已触发: " + taskName)
                : Result.error(404, "任务不存在或触发失败: " + taskName);
    }

    @Operation(summary = "暂停任务")
    @PostMapping("/pause/{taskName}")
    public Result<String> pause(@PathVariable String taskName) {
        return quartzTaskService.pause(taskName)
                ? Result.success("任务已暂停: " + taskName)
                : Result.error(500, "暂停失败: " + taskName);
    }

    @Operation(summary = "恢复任务")
    @PostMapping("/resume/{taskName}")
    public Result<String> resume(@PathVariable String taskName) {
        return quartzTaskService.resume(taskName)
                ? Result.success("任务已恢复: " + taskName)
                : Result.error(500, "恢复失败: " + taskName);
    }

    @Operation(summary = "修改任务 cron 表达式")
    @PostMapping("/cron/{taskName}")
    public Result<String> updateCron(@PathVariable String taskName, @RequestParam String cron) {
        return quartzTaskService.updateCron(taskName, cron)
                ? Result.success("cron 已更新: " + taskName + " -> " + cron)
                : Result.error(400, "cron 更新失败（任务不存在或表达式非法）: " + taskName);
    }
}
