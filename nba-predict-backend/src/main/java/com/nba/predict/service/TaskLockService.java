package com.nba.predict.service;

/**
 * 定时任务数据库锁。
 *
 * <p>Quartz 集群模式保证「同一触发器同一时刻只有一个节点拿到」，但仍可能出现：
 * 手动触发与定时触发撞车、misfire 补跑、任务执行超时后下一轮又被调度等情况。
 * 这里再加一层业务级数据库锁，保证同一任务名在任一时刻只有一个执行体。</p>
 */
public interface TaskLockService {

    /**
     * 尝试获取锁。
     *
     * @param taskName       任务名（与 schedule_task_log.task_name 一致）
     * @param owner          持有者标识（实例名 + 触发实例 ID）
     * @param leaseSeconds   锁最长持有秒数
     * @return true 表示获取成功，可以执行
     */
    boolean tryLock(String taskName, String owner, long leaseSeconds);

    /**
     * 释放锁（仅持有者本人可释放）。
     */
    void unlock(String taskName, String owner);

    /**
     * 查询任务当前是否被锁定，供运维接口展示。
     */
    boolean isLocked(String taskName);
}
