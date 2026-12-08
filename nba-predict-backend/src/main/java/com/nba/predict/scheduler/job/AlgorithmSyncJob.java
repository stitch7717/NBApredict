package com.nba.predict.scheduler.job;

import com.nba.predict.common.SpringContextHolder;
import com.nba.predict.scheduler.DataUpdateTask;
import com.nba.predict.scheduler.OptimizationTask;
import lombok.extern.slf4j.Slf4j;
import org.quartz.JobDataMap;
import org.quartz.JobExecutionContext;
import org.quartz.JobExecutionException;
import org.springframework.scheduling.quartz.QuartzJobBean;

/**
 * 算法侧同步任务的 Quartz Job。
 *
 * <p>一个 Job 类按 {@code taskName} 分发到具体业务动作，任务定义、cron、暂停状态都存在
 * QRTZ_* 表里，可在运行时通过运维接口调整，不需要改代码重启。</p>
 *
 * <p>Job 实例由 Quartz 通过无参构造创建，Bean 通过 {@link SpringContextHolder} 获取。</p>
 */
@Slf4j
public class AlgorithmSyncJob extends QuartzJobBean {

    /** JobDataMap key：任务名 */
    public static final String DATA_TASK_NAME = "taskName";
    /** JobDataMap key：触发类型（SCHEDULED / MANUAL），手动触发时由运维接口写入 */
    public static final String DATA_TRIGGER_TYPE = "triggerType";

    @Override
    protected void executeInternal(JobExecutionContext context) throws JobExecutionException {
        JobDataMap dataMap = context.getMergedJobDataMap();
        String taskName = dataMap.getString(DATA_TASK_NAME);
        String triggerType = dataMap.containsKey(DATA_TRIGGER_TYPE)
                ? dataMap.getString(DATA_TRIGGER_TYPE)
                : "SCHEDULED";

        String owner;
        try {
            owner = context.getScheduler().getSchedulerInstanceId() + "#" + context.getFireInstanceId();
        } catch (Exception e) {
            owner = "unknown#" + context.getFireInstanceId();
        }

        DataUpdateTask dataUpdateTask = SpringContextHolder.getBean(DataUpdateTask.class);
        OptimizationTask optimizationTask = SpringContextHolder.getBean(OptimizationTask.class);

        log.info("Quartz 触发任务 task={} trigger={} owner={}", taskName, triggerType, owner);

        switch (taskName == null ? "" : taskName) {
            case DataUpdateTask.TASK_PLAYER_TEAM ->
                    dataUpdateTask.updatePlayerAndTeamData(triggerType, owner);
            case DataUpdateTask.TASK_MATCHUP ->
                    dataUpdateTask.updateMatchupData(triggerType, owner);
            case DataUpdateTask.TASK_ODDS ->
                    dataUpdateTask.updateOddsData(triggerType, owner);
            case OptimizationTask.TASK_WEIGHT ->
                    optimizationTask.runWeightOptimization(triggerType, owner);
            case OptimizationTask.TASK_DATASOURCE ->
                    optimizationTask.runDataSourceEvaluation(triggerType, owner);
            default -> throw new JobExecutionException("未注册的定时任务: " + taskName);
        }
    }
}
