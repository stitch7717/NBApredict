package com.nba.predict.service.impl;

import com.nba.predict.service.TaskLockService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * 基于数据库行的任务锁实现。
 *
 * <p>加锁分两步，两步都是单条原子 SQL，不依赖应用层锁，也不占用长事务：</p>
 * <ol>
 *   <li>抢占已过期（或不存在锁记录）的行：{@code UPDATE ... WHERE task_name = ? AND expire_at < NOW()}，
 *       受影响行数为 1 即抢到；</li>
 *   <li>若上一步没有命中，尝试 {@code INSERT IGNORE} 新建锁行，主键冲突则说明已被他人持有。</li>
 * </ol>
 *
 * <p>锁带过期时间（lease），实例在执行中宕机时锁会自动失效，不会把任务永久卡死。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TaskLockServiceImpl implements TaskLockService {

    private final JdbcTemplate jdbcTemplate;

    private static final String UPSERT_EXPIRED = """
            UPDATE schedule_task_lock
               SET locked_by = ?, locked_at = NOW(), expire_at = DATE_ADD(NOW(), INTERVAL ? SECOND), fire_instance_id = ?
             WHERE task_name = ? AND expire_at < NOW()
            """;

    private static final String INSERT_NEW = """
            INSERT IGNORE INTO schedule_task_lock
                (task_name, locked_by, locked_at, expire_at, fire_instance_id)
            VALUES (?, ?, NOW(), DATE_ADD(NOW(), INTERVAL ? SECOND), ?)
            """;

    private static final String RELEASE = """
            UPDATE schedule_task_lock
               SET expire_at = NOW()
             WHERE task_name = ? AND locked_by = ?
            """;

    private static final String CHECK = """
            SELECT COUNT(1) FROM schedule_task_lock
             WHERE task_name = ? AND expire_at >= NOW()
            """;

    @Override
    public boolean tryLock(String taskName, String owner, long leaseSeconds) {
        try {
            int updated = jdbcTemplate.update(UPSERT_EXPIRED, owner, leaseSeconds, owner, taskName);
            if (updated == 1) {
                return true;
            }
            int inserted = jdbcTemplate.update(INSERT_NEW, taskName, owner, leaseSeconds, owner);
            return inserted == 1;
        } catch (Exception e) {
            // 锁表不可用时不能让调度整体瘫痪：记录告警并放行，由业务自身的幂等逻辑兜底
            log.error("获取任务锁失败，按放行处理 task={} owner={}", taskName, owner, e);
            return true;
        }
    }

    @Override
    public void unlock(String taskName, String owner) {
        try {
            jdbcTemplate.update(RELEASE, taskName, owner);
        } catch (Exception e) {
            log.warn("释放任务锁失败 task={} owner={}", taskName, owner, e);
        }
    }

    @Override
    public boolean isLocked(String taskName) {
        try {
            Integer count = jdbcTemplate.queryForObject(CHECK, Integer.class, taskName);
            return count != null && count > 0;
        } catch (Exception e) {
            log.warn("查询任务锁状态失败 task={}", taskName, e);
            return false;
        }
    }
}
