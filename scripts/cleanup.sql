-- 压测产生的测试账号清理（账号统一前缀 lt_）
-- 用法：mysql -uroot -p -D nba_predict < scripts/cleanup.sql
DELETE FROM sys_user WHERE username LIKE 'lt\_%';

-- 压测期间产生的定时任务执行日志（可选）
-- DELETE FROM schedule_task_log WHERE trigger_type = 'MANUAL' AND execute_time >= '2026-12-07 00:00:00';
