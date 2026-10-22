-- A03 心理知识内容管理；先完成账号管理迁移，备份并停止旧应用后执行。
-- 不导入医学内容或虚构专业审核，不更新筛查规则或任何历史学生数据。
USE student_mental;

CREATE TABLE IF NOT EXISTS knowledge_article (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    current_version INT NOT NULL DEFAULT 1,
    revision BIGINT NOT NULL DEFAULT 0 COMMENT '内容、审核及启停共用的并发修订号',
    enabled TINYINT(1) NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='知识条目当前版本及启用状态';

CREATE TABLE IF NOT EXISTS knowledge_version (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    article_id BIGINT NOT NULL,
    version INT NOT NULL,
    title VARCHAR(120) NOT NULL,
    category VARCHAR(80) NOT NULL,
    manifestations TEXT NOT NULL,
    assessment_guide TEXT NOT NULL,
    applicability VARCHAR(1000) NOT NULL,
    source_name VARCHAR(200) NOT NULL,
    source_url VARCHAR(1000) NOT NULL,
    created_by BIGINT NOT NULL COMMENT '录入管理员，非专业审核人',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reviewer_name VARCHAR(80) NULL COMMENT '外部专业审核人，由管理员据实登记',
    reviewed_on DATE NULL,
    review_evidence VARCHAR(500) NULL COMMENT '审核依据网址或文件编号，不自动核验',
    review_recorded_by BIGINT NULL,
    review_recorded_at DATETIME NULL,
    UNIQUE KEY uk_knowledge_version (article_id, version),
    CONSTRAINT fk_knowledge_article FOREIGN KEY (article_id) REFERENCES knowledge_article(id),
    CONSTRAINT fk_knowledge_creator FOREIGN KEY (created_by) REFERENCES sys_user(id),
    CONSTRAINT fk_knowledge_review_recorder FOREIGN KEY (review_recorded_by) REFERENCES sys_user(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='知识正文不可覆盖版本及一次性专业审核登记';

-- 两条 CREATE 可在异常中断后重跑补建；IF NOT EXISTS 不修复同名错误表，需核对实际结构。
