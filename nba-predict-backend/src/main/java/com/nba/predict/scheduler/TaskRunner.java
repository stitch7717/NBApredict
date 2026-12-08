package com.nba.predict.scheduler;

import com.nba.predict.config.TaskProperties;
import com.nba.predict.entity.ScheduleTaskLog;
import com.nba.predict.mapper.ScheduleTaskLogMapper;
import com.nba.predict.service.TaskLockService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * 任务执行统一入口：数据库锁 → 执行 → 写执行日志。
 *
 * <p>定时触发（Quartz）与手动触发（运维接口）都走这里，保证两条路径的幂等与留痕一致。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TaskRunner {

    private final TaskLockService taskLockService;
    private final ScheduleTaskLogMapper taskLogMapper;
    private final TaskProperties taskProperties;

    /** 任务动作：返回可读的执行结果摘要，抛异常视为失败 */
    @FunctionalInterface
    public interface TaskAction {
        String run() throws Exception;
    }

    /**
     * 执行一次任务。
     *
     * @param taskName    任务名（唯一标识，同时作为锁键）
     * @param taskGroup   任务分组（DATA_UPDATE / ODDS_UPDATE / OPTIMIZATION）
     * @param triggerType SCHEDULED / MANUAL
     * @param owner       执行体标识（实例 ID + fireInstanceId）
     * @param action      实际业务动作
     * @return true 表示真正执行了；false 表示因锁冲突被跳过
     */
    public boolean run(String taskName, String taskGroup, String triggerType, String owner, TaskAction action) {
        if (!taskLockService.tryLock(taskName, owner, taskProperties.getLockLeaseSeconds())) {
            log.warn("任务 {} 已被其他执行体持有，本次触发跳过（trigger={}）", taskName, triggerType);
            recordSkipped(taskName, taskGroup, triggerType);
            return false;
        }

        ScheduleTaskLog taskLog = startTask(taskName, taskGroup, triggerType);
        com.nba.predict.common.CallContext.set(taskName);
        try {
            String result = action.run();
            finishTask(taskLog, "SUCCESS", result);
            log.info("任务 {} 执行完成（trigger={}）", taskName, triggerType);
            return true;
        } catch (Exception e) {
            finishTask(taskLog, "FAIL", e.getMessage());
            log.error("任务 {} 执行失败（trigger={}）: {}", taskName, triggerType, e.getMessage(), e);
            return false;
        } finally {
            com.nba.predict.common.CallContext.clear();
            taskLockService.unlock(taskName, owner);
        }
    }

    private void recordSkipped(String taskName, String taskGroup, String triggerType) {
        ScheduleTaskLog taskLog = startTask(taskName, taskGroup, triggerType);
        taskLog.setFinishTime(LocalDateTime.now());
        taskLog.setDuration(0);
        taskLog.setExecuteStatus("SKIPPED");
        taskLog.setResult("任务锁被占用，本次触发跳过");
        taskLogMapper.updateById(taskLog);
    }

    private ScheduleTaskLog startTask(String taskName, String taskGroup, String triggerType) {
        ScheduleTaskLog taskLog = new ScheduleTaskLog();
        taskLog.setTaskName(taskName);
        taskLog.setTaskGroup(taskGroup);
        taskLog.setExecuteTime(LocalDateTime.now());
        taskLog.setExecuteStatus("RUNNING");
        taskLog.setTriggerType(triggerType);
        taskLog.setRetryCount(0);
        taskLog.setMaxRetry(1);
        taskLogMapper.insert(taskLog);
        return taskLog;
    }

    private void finishTask(ScheduleTaskLog taskLog, String status, String result) {
        taskLog.setFinishTime(LocalDateTime.now());
        taskLog.setDuration((int) Duration.between(taskLog.getExecuteTime(), taskLog.getFinishTime()).getSeconds());
        taskLog.setExecuteStatus(status);
        if ("FAIL".equals(status)) {
            taskLog.setErrorMsg(result);
        } else {
            taskLog.setResult(result);
        }
        taskLogMapper.updateById(taskLog);
    }
}
