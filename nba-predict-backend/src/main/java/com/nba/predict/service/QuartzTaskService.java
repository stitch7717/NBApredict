package com.nba.predict.service;

import java.util.List;
import java.util.Map;

/**
 * Quartz 任务运维能力：查看、暂停、恢复、立即触发、修改 cron。
 */
public interface QuartzTaskService {

    /** 所有任务定义及其触发器状态 */
    List<Map<String, Object>> listJobs();

    /** 单个任务详情（含下次触发时间、是否被业务锁占用） */
    Map<String, Object> detail(String taskName);

    boolean pause(String taskName);

    boolean resume(String taskName);

    /** 立即触发一次（走与定时触发完全相同的锁与日志链路） */
    boolean triggerNow(String taskName);

    /** 修改 cron 表达式并持久化到 QRTZ_CRON_TRIGGERS */
    boolean updateCron(String taskName, String cron);
}
