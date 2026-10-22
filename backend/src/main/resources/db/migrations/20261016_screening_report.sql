-- 前置：批次、A01、A02、screening_tasks；先备份并停旧应用。保留全部旧报告与旧配置。
USE student_mental;

CREATE TABLE IF NOT EXISTS screening_intake (
    batch_id VARCHAR(36) PRIMARY KEY,
    user_id BIGINT NOT NULL,
    task_id BIGINT NOT NULL,
    narrative TEXT COMMENT '自述密文；不发送给 AI，不向教师展示',
    duration VARCHAR(30) NOT NULL DEFAULT 'NOT_PROVIDED',
    impact VARCHAR(20) NOT NULL DEFAULT 'NOT_PROVIDED',
    help_seeking VARCHAR(20) NOT NULL DEFAULT 'NOT_PROVIDED',
    adult_confirmed TINYINT(1) NOT NULL,
    share_summary TINYINT(1) NOT NULL DEFAULT 0,
    rule_version VARCHAR(60) NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_intake_user (user_id),
    CONSTRAINT fk_intake_batch FOREIGN KEY (batch_id) REFERENCES screening_task_student(batch_id),
    CONSTRAINT fk_intake_user FOREIGN KEY (user_id) REFERENCES sys_user(id),
    CONSTRAINT fk_intake_task FOREIGN KEY (task_id) REFERENCES screening_task(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='本人任务初筛信息；共享授权默认关闭';

DROP PROCEDURE IF EXISTS sms_add_screening_column;
DELIMITER $$
CREATE PROCEDURE sms_add_screening_column(IN table_arg VARCHAR(64), IN column_arg VARCHAR(64), IN definition_arg VARCHAR(255))
BEGIN
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE()
        AND table_name=table_arg AND column_name=column_arg) THEN
        SET @screening_ddl=CONCAT('ALTER TABLE `',table_arg,'` ADD COLUMN `',column_arg,'` ',definition_arg);
        PREPARE screening_statement FROM @screening_ddl;
        EXECUTE screening_statement;
        DEALLOCATE PREPARE screening_statement;
    END IF;
END$$
DELIMITER ;
CALL sms_add_screening_column('scale_record','questionnaire_version','VARCHAR(60) NULL');
CALL sms_add_screening_column('assessment','rule_version','VARCHAR(60) NULL');
CALL sms_add_screening_column('assessment','focus_direction','VARCHAR(30) NULL');
CALL sms_add_screening_column('assessment','safety_concern','TINYINT(1) NULL');
CALL sms_add_screening_column('assessment','review_required','TINYINT(1) NULL');
CALL sms_add_screening_column('assessment','review_reasons','TEXT NULL');
CALL sms_add_screening_column('assessment','intake_snapshot','TEXT NULL');
CALL sms_add_screening_column('risk_record','batch_id','VARCHAR(36) NULL');
CALL sms_add_screening_column('risk_record','task_id','BIGINT NULL');
CALL sms_add_screening_column('risk_record','rule_version','VARCHAR(60) NULL');
DROP PROCEDURE sms_add_screening_column;
-- 旧 rule_version 为 NULL，表示未记录旧版本；禁止补造或按新规则回填旧结论。
