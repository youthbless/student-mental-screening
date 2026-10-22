-- 前置：批次、A01、A02、screening_tasks、screening_report。先备份、停旧应用。
-- 只扩展复核记录，不改变旧说明、已复核状态、原操作者、时间或报告结论。
USE student_mental;

ALTER TABLE risk_record
    ADD COLUMN review_suggestion VARCHAR(40) NULL COMMENT '教师显式选择；旧记录不补造',
    ADD COLUMN review_version BIGINT NOT NULL DEFAULT 0 COMMENT '依据或处理记录变更版本',
    ADD COLUMN review_basis_version BIGINT NULL COMMENT '最近说明保存时的版本',
    ADD COLUMN review_updated_at DATETIME NULL COMMENT '最近处理记录保存时间';

-- 一次性迁移，不重复执行。新库使用最新 schema.sql，无需本迁移。
