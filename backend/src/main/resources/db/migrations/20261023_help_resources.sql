-- A04 求助资源及 S06 目录联动；完成 A01 账号迁移后，备份并停止旧应用再执行。
-- 只建空表，不将旧前端联系方式导入为已核对资源，不改账号或学生历史数据。
USE student_mental;

CREATE TABLE IF NOT EXISTS help_resource (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    resource_name VARCHAR(80) NOT NULL,
    contact VARCHAR(200) NOT NULL COMMENT '联系方式或线下求助渠道，纯文本',
    description VARCHAR(1000) NOT NULL,
    enabled TINYINT(1) NOT NULL DEFAULT 0,
    revision BIGINT NOT NULL DEFAULT 0,
    verification_basis VARCHAR(500) NULL COMMENT '管理员登记的来源或校内确认依据，不自动核验',
    verified_on DATE NULL,
    verified_by BIGINT NULL,
    verified_at DATETIME NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_resource_enabled (enabled, id),
    CONSTRAINT fk_resource_verifier FOREIGN KEY (verified_by) REFERENCES sys_user(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='求助资源，修改后停用、启用前登记核对依据';

-- 可重跑补建缺表；IF NOT EXISTS 不修复同名错误结构，执行后核对实际表定义。
