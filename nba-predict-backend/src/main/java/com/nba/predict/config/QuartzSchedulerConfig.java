package com.nba.predict.config;

import com.nba.predict.scheduler.DataUpdateTask;
import com.nba.predict.scheduler.OptimizationTask;
import com.nba.predict.scheduler.job.AlgorithmSyncJob;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.quartz.*;
import org.quartz.spi.JobFactory;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.quartz.SpringBeanJobFactory;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Quartz 调度配置：JobFactory + 任务定义注册。
 *
 * <p>任务定义在启动时按「不存在才注册」的策略写入 QRTZ_JOB_DETAILS / QRTZ_TRIGGERS，
 * 因此运行时通过运维接口改过的 cron、暂停状态在重启后依然保留（持久化在数据库里）。</p>
 */
@Slf4j
@Configuration
@RequiredArgsConstructor
public class QuartzSchedulerConfig implements SmartInitializingSingleton {

    public static final String JOB_GROUP = "NBA_TASK";
    public static final String TRIGGER_GROUP = "NBA_TRIGGER";

    private final Scheduler scheduler;

    /** 任务名 → cron 表达式 */
    private static final Map<String, String> TASK_CRON = new LinkedHashMap<>();

    static {
        TASK_CRON.put(DataUpdateTask.TASK_MATCHUP, "0 0 1 * * ?");          // 每日 01:00
        TASK_CRON.put(DataUpdateTask.TASK_PLAYER_TEAM, "0 0 3 * * ?");      // 每日 03:00
        TASK_CRON.put(DataUpdateTask.TASK_ODDS, "0 */30 * * * ?");          // 每 30 分钟
        TASK_CRON.put(OptimizationTask.TASK_WEIGHT, "0 0 4 ? * MON");       // 每周一 04:00
        TASK_CRON.put(OptimizationTask.TASK_DATASOURCE, "0 0 5 ? * MON");   // 每周一 05:00
    }

    /** 让 Job 实例能被 Spring 容器装配（属性/字段注入） */
    @Bean
    public JobFactory quartzJobFactory() {
        return new SpringBeanJobFactory();
    }

    @Override
    public void afterSingletonsInstantiated() {
        try {
            for (Map.Entry<String, String> entry : TASK_CRON.entrySet()) {
                registerIfAbsent(entry.getKey(), entry.getValue());
            }
        } catch (SchedulerException e) {
            log.error("注册 Quartz 任务失败", e);
            throw new IllegalStateException("注册 Quartz 任务失败", e);
        }
    }

    private void registerIfAbsent(String taskName, String cron) throws SchedulerException {
        JobKey jobKey = JobKey.jobKey(taskName, JOB_GROUP);
        if (scheduler.checkExists(jobKey)) {
            log.info("Quartz 任务已存在，跳过注册: {}", taskName);
            return;
        }

        JobDetail jobDetail = JobBuilder.newJob(AlgorithmSyncJob.class)
                .withIdentity(jobKey)
                .withDescription("算法侧同步任务: " + taskName)
                .usingJobData(AlgorithmSyncJob.DATA_TASK_NAME, taskName)
                .storeDurably()
                .build();

        Trigger trigger = TriggerBuilder.newTrigger()
                .withIdentity(TriggerKey.triggerKey(taskName, TRIGGER_GROUP))
                .forJob(jobKey)
                .withDescription("cron: " + cron)
                .withSchedule(CronScheduleBuilder.cronSchedule(cron)
                        // misfire 不补跑：错过的调度直接丢弃，避免停机恢复后一次性灌爆算法服务
                        .withMisfireHandlingInstructionDoNothing())
                .build();

        scheduler.scheduleJob(jobDetail, trigger);
        log.info("已注册 Quartz 任务 {} cron={}", taskName, cron);
    }
}
