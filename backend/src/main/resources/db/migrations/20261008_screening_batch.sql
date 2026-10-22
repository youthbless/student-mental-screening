-- ============================================================
-- 筛查批次增量迁移 (2026-10-08)
-- 适用范围：已有旧版数据库，添加批次合并与报告依据快照字段
-- 执行前请备份数据库
-- ============================================================

USE student_mental;

-- 1. scale_record 新增筛查批次字段
ALTER TABLE scale_record
    ADD COLUMN IF NOT EXISTS batch_id VARCHAR(36) COMMENT '筛查批次 UUID；历史记录为空';

-- 2. 同一用户同批次同量表只能提交一次
ALTER TABLE scale_record
    ADD UNIQUE INDEX IF NOT EXISTS uk_scale_batch_type (user_id, batch_id, scale_type);

-- 3. assessment 新增合并来源与规则依据快照
ALTER TABLE assessment
    ADD COLUMN IF NOT EXISTS other_scale_record_id BIGINT COMMENT '当时参与合并的另一份量表ID';

ALTER TABLE assessment
    ADD COLUMN IF NOT EXISTS risk_reason VARCHAR(500) COMMENT '生成报告时的规则分级依据';

-- 说明：
-- - 旧记录的新增字段保持 NULL，不推断历史轮次、不改写旧等级
-- - 已生成的待处置预警不会因新一轮低分自动撤销
-- - 迁移脚本不是重复执行脚本，应用启动时不会自动执行
-- - 应在停止旧版应用后完成迁移，再一起启动新前后端
