package com.nba.predict.service.impl;

import com.nba.predict.config.QuartzSchedulerConfig;
import com.nba.predict.scheduler.job.AlgorithmSyncJob;
import com.nba.predict.service.QuartzTaskService;
import com.nba.predict.service.TaskLockService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.quartz.*;
import org.quartz.impl.matchers.GroupMatcher;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Quartz 运维能力实现。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class QuartzTaskServiceImpl implements QuartzTaskService {

    private final Scheduler scheduler;
    private final TaskLockService taskLockService;

    @Override
    public List<Map<String, Object>> listJobs() {
        List<Map<String, Object>> result = new ArrayList<>();
        try {
            for (JobKey jobKey : scheduler.getJobKeys(GroupMatcher.jobGroupEquals(QuartzSchedulerConfig.JOB_GROUP))) {
                result.add(buildDetail(jobKey));
            }
        } catch (SchedulerException e) {
            log.error("查询 Quartz 任务列表失败", e);
        }
        return result;
    }

    @Override
    public Map<String, Object> detail(String taskName) {
        try {
            JobKey jobKey = JobKey.jobKey(taskName, QuartzSchedulerConfig.JOB_GROUP);
            if (!scheduler.checkExists(jobKey)) {
                return null;
            }
            return buildDetail(jobKey);
        } catch (SchedulerException e) {
            log.error("查询任务详情失败 task={}", taskName, e);
            return null;
        }
    }

    @Override
    public boolean pause(String taskName) {
        try {
            scheduler.pauseJob(JobKey.jobKey(taskName, QuartzSchedulerConfig.JOB_GROUP));
            return true;
        } catch (SchedulerException e) {
            log.error("暂停任务失败 task={}", taskName, e);
            return false;
        }
    }

    @Override
    public boolean resume(String taskName) {
        try {
            scheduler.resumeJob(JobKey.jobKey(taskName, QuartzSchedulerConfig.JOB_GROUP));
            return true;
        } catch (SchedulerException e) {
            log.error("恢复任务失败 task={}", taskName, e);
            return false;
        }
    }

    @Override
    public boolean triggerNow(String taskName) {
        try {
            JobKey jobKey = JobKey.jobKey(taskName, QuartzSchedulerConfig.JOB_GROUP);
            if (!scheduler.checkExists(jobKey)) {
                return false;
            }
            JobDataMap data = new JobDataMap();
            data.put(AlgorithmSyncJob.DATA_TRIGGER_TYPE, "MANUAL");
            scheduler.triggerJob(jobKey, data);
            return true;
        } catch (SchedulerException e) {
            log.error("手动触发任务失败 task={}", taskName, e);
            return false;
        }
    }

    @Override
    public boolean updateCron(String taskName, String cron) {
        try {
            TriggerKey triggerKey = TriggerKey.triggerKey(taskName, QuartzSchedulerConfig.TRIGGER_GROUP);
            CronTrigger oldTrigger = (CronTrigger) scheduler.getTrigger(triggerKey);
            if (oldTrigger == null) {
                return false;
            }
            CronTrigger newTrigger = oldTrigger.getTriggerBuilder()
                    .withSchedule(CronScheduleBuilder.cronSchedule(cron)
                            .withMisfireHandlingInstructionDoNothing())
                    .build();
            scheduler.rescheduleJob(triggerKey, newTrigger);
            return true;
        } catch (Exception e) {
            log.error("修改任务 cron 失败 task={} cron={}", taskName, cron, e);
            return false;
        }
    }

    private Map<String, Object> buildDetail(JobKey jobKey) throws SchedulerException {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("taskName", jobKey.getName());
        item.put("group", jobKey.getGroup());

        List<? extends Trigger> triggers = scheduler.getTriggersOfJob(jobKey);
        if (!triggers.isEmpty()) {
            Trigger trigger = triggers.get(0);
            item.put("triggerName", trigger.getKey().getName());
            item.put("nextFireTime", trigger.getNextFireTime());
            item.put("previousFireTime", trigger.getPreviousFireTime());
            item.put("triggerState", scheduler.getTriggerState(trigger.getKey()).name());
            if (trigger instanceof CronTrigger cronTrigger) {
                item.put("cron", cronTrigger.getCronExpression());
            }
        }
        item.put("locked", taskLockService.isLocked(jobKey.getName()));
        return item;
    }
}
