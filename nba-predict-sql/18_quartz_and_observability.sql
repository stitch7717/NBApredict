-- ============================================================
-- 18. Quartz 调度支撑表 + 远程调用埋点表
-- 说明：QRTZ_* 系列表由 spring.quartz.jdbc.initialize-schema=always 在启动时
--       通过 classpath:quartz/tables_mysql_idempotent.sql 幂等创建，无需手工执行。
--       本文件只补充业务自建的两张表。
-- ============================================================

-- 任务业务锁：保证同一任务名在任一时刻只有一个执行体
-- Quartz 集群模式解决「同一触发器只被一个节点拿到」，本表解决
-- 「定时触发 / 手动触发 / misfire 补跑 撞车」时的业务级互斥。
CREATE TABLE IF NOT EXISTS schedule_task_lock (
    task_name        VARCHAR(100) NOT NULL COMMENT '任务名（与 schedule_task_log.task_name 一致）',
    locked_by        VARCHAR(128) NOT NULL COMMENT '持有者：调度实例ID#fireInstanceId',
    locked_at        DATETIME     NOT NULL COMMENT '加锁时间',
    expire_at        DATETIME     NOT NULL COMMENT '锁过期时间，到期自动失效（防实例宕机卡死任务）',
    fire_instance_id VARCHAR(128) COMMENT 'Quartz 触发实例 ID',
    PRIMARY KEY (task_name),
    KEY idx_expire_at (expire_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='定时任务业务锁';

-- 远程调用埋点：记录算法服务每次调用的耗时、参数与异常
CREATE TABLE IF NOT EXISTS remote_call_log (
    id             BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键',
    caller         VARCHAR(100) COMMENT '调用来源：接口入口或定时任务名',
    method         VARCHAR(10)  NOT NULL COMMENT 'HTTP 方法',
    path           VARCHAR(200) NOT NULL COMMENT '调用路径',
    request_params TEXT COMMENT '请求参数',
    status         VARCHAR(20)  NOT NULL COMMENT 'SUCCESS / FAIL / CIRCUIT_OPEN',
    http_status    INT COMMENT 'HTTP 状态码',
    duration_ms    BIGINT COMMENT '耗时（毫秒）',
    retry_count    INT DEFAULT 0 COMMENT '实际重试次数',
    error_msg      TEXT COMMENT '异常信息',
    create_time    DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    KEY idx_path_time (path, create_time),
    KEY idx_status_time (status, create_time),
    KEY idx_caller (caller)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='远程调用埋点日志';

-- 执行日志表补充：允许 SKIPPED 状态（任务锁被占用时跳过）
-- execute_status 为 VARCHAR(20)，无需 DDL 变更，此处仅作说明。
