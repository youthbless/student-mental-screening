-- 列表查询性能：为审计日志与风险记录补二级索引；执行前先备份数据库。
-- audit_log 此前仅主键，管理端日志页每次分页（计数+取页）都是全表扫描；
--   过滤条件固定为 BINARY l.action IN (...)（覆盖全部动作取值，无选择性），
--   有效选择性来自 operatorId 与时间倒序，故建 (user_id, created_at) 与 (created_at)，
--   不建 action 索引：BINARY 前缀使其失效。
-- risk_record 用 (user_id, task_id, batch_id, status) 替换单列 idx_risk_user：
--   前缀 user_id 同时服务教师预警列表 JOIN（RiskRecordMapper）与看板计数（DashboardService），
--   四列全等值命中统计待办子查询（TeacherTaskStatisticsMapper 的 pending_count，每任务-学生执行一次）。
-- 未动的表：assessment（idx_assessment_user 覆盖每学生子查询，行数小）、
--   scale_record（uk_scale_batch_type 唯一键已覆盖教师端三列关联）、
--   screening_task_student（主键 (task_id, student_id) 已覆盖任务关联）。
USE student_mental;

ALTER TABLE audit_log
    ADD KEY idx_audit_user_time (user_id, created_at),
    ADD KEY idx_audit_time (created_at);

ALTER TABLE risk_record
    DROP KEY idx_risk_user,
    ADD KEY idx_risk_user_task_batch_status (user_id, task_id, batch_id, status);

-- 执行说明：
-- 1) 先备份：mysqldump -u<user> -p student_mental > backup_before_indexes.sql
-- 2) 执行：mysql -u<user> -p student_mental < 20261029_list_indexes.sql
-- 3) 验证：SHOW INDEX FROM audit_log; SHOW INDEX FROM risk_record;
--    应分别看到 idx_audit_user_time、idx_audit_time 与 idx_risk_user_task_batch_status。
-- 4) 可重跑性：ALTER 无 IF NOT EXISTS 等价语法，重复执行报 1061（索引重名）属预期，以 SHOW INDEX 为准。
-- 写入影响：audit_log 为追加型表，两条索引各增加一次 B+ 树插入；risk_record 写入频率同评估提交，可忽略。
