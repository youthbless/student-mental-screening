-- 学生心理状态辅助筛查与预警系统 数据库初始化脚本
-- 执行方式：mysql -uroot -p < schema.sql

CREATE DATABASE IF NOT EXISTS student_mental DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE student_mental;

-- 用户表
CREATE TABLE IF NOT EXISTS sys_user (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    username    VARCHAR(50)  NOT NULL UNIQUE COMMENT '登录名',
    password    VARCHAR(100) NOT NULL COMMENT 'BCrypt 加密密码',
    real_name   VARCHAR(50)  COMMENT '真实姓名（展示时可脱敏）',
    role        VARCHAR(20)  NOT NULL DEFAULT 'STUDENT' COMMENT '角色：STUDENT/COUNSELOR/ADMIN',
    enabled     TINYINT(1)   NOT NULL DEFAULT 1 COMMENT '账号是否启用',
    token_version BIGINT    NOT NULL DEFAULT 0 COMMENT '登录会话版本；账号权限或密码变更时递增',
    student_no  VARCHAR(50)  COMMENT '学号',
    phone       VARCHAR(20)  COMMENT '手机号',
    created_at  DATETIME     DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_user_student_no (student_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户表';

-- 单层班级与学生当前归属（A02）
CREATE TABLE IF NOT EXISTS school_class (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    class_name VARCHAR(80) NOT NULL,
    teacher_id BIGINT NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_school_class_name (class_name),
    KEY idx_class_teacher (teacher_id),
    CONSTRAINT fk_class_teacher FOREIGN KEY (teacher_id) REFERENCES sys_user(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='单层班级，每班一名负责教师';

CREATE TABLE IF NOT EXISTS class_student (
    student_id BIGINT PRIMARY KEY,
    class_id BIGINT NOT NULL,
    assigned_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_student_class (class_id),
    CONSTRAINT fk_class_student_user FOREIGN KEY (student_id) REFERENCES sys_user(id),
    CONSTRAINT fk_class_student_class FOREIGN KEY (class_id) REFERENCES school_class(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='学生当前归属，每名学生最多一个班级';

-- 教师筛查任务与发布时名单快照（S02/T02）
CREATE TABLE IF NOT EXISTS screening_task (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    class_id BIGINT NOT NULL,
    publisher_id BIGINT NOT NULL,
    title VARCHAR(80) NOT NULL,
    deadline DATETIME NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_task_class (class_id),
    CONSTRAINT fk_task_class FOREIGN KEY (class_id) REFERENCES school_class(id),
    CONSTRAINT fk_task_publisher FOREIGN KEY (publisher_id) REFERENCES sys_user(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='教师发布的单班一次性筛查任务';

CREATE TABLE IF NOT EXISTS screening_task_student (
    task_id BIGINT NOT NULL,
    student_id BIGINT NOT NULL,
    batch_id VARCHAR(36) NOT NULL,
    PRIMARY KEY (task_id, student_id),
    UNIQUE KEY uk_task_student_batch (batch_id),
    KEY idx_task_student_user (student_id),
    CONSTRAINT fk_task_student_task FOREIGN KEY (task_id) REFERENCES screening_task(id),
    CONSTRAINT fk_task_student_user FOREIGN KEY (student_id) REFERENCES sys_user(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='发布时名单快照及每名学生固定轮次';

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


-- 知情同意记录
CREATE TABLE IF NOT EXISTS consent_record (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id    BIGINT NOT NULL COMMENT '用户ID',
    version    VARCHAR(20) DEFAULT '1.0' COMMENT '同意书版本',
    agreed     TINYINT(1)  DEFAULT 0 COMMENT '是否同意',
    agreed_at  DATETIME COMMENT '同意时间',
    created_at DATETIME    DEFAULT CURRENT_TIMESTAMP,
    KEY idx_consent_user (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='知情同意记录';

-- 量表作答记录
CREATE TABLE IF NOT EXISTS scale_record (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id     BIGINT NOT NULL COMMENT '用户ID',
    batch_id    VARCHAR(36) COMMENT '筛查批次 UUID；历史记录为空',
    questionnaire_version VARCHAR(60),
    scale_type  VARCHAR(20) NOT NULL COMMENT '量表类型：PHQ9/GAD7',
    answers     TEXT COMMENT '各题得分 JSON；新写入为 vN: AES-GCM 密文，历史明文仍可读',
    total_score INT COMMENT '总分',
    severity    VARCHAR(20) COMMENT '随本行保存的症状程度。PHQ-9：NONE/MILD/MODERATE/MODERATELY_SEVERE/SEVERE；GAD-7 无 MODERATELY_SEVERE',
    created_at  DATETIME DEFAULT CURRENT_TIMESTAMP,
    KEY idx_scale_user (user_id),
    UNIQUE KEY uk_scale_batch_type (user_id, batch_id, scale_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='量表作答记录';

-- 评估报告（摘要、建议、风险等级）
CREATE TABLE IF NOT EXISTS assessment (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id         BIGINT NOT NULL COMMENT '用户ID',
    scale_record_id BIGINT COMMENT '关联的量表作答ID',
    other_scale_record_id BIGINT COMMENT '当时参与合并的另一份量表ID',
    risk_reason     VARCHAR(500) COMMENT '生成报告时的规则分级依据',
    ai_summary      TEXT COMMENT 'AI 摘要；新写入为 vN: AES-GCM 密文，历史明文仍可读',
    ai_suggestion   TEXT COMMENT 'AI 建议；新写入为 vN: AES-GCM 密文，历史明文仍可读',
    rule_version VARCHAR(60),
    focus_direction VARCHAR(30),
    safety_concern TINYINT(1),
    review_required TINYINT(1),
    review_reasons TEXT,
    intake_snapshot TEXT,
    risk_level      VARCHAR(20) COMMENT '仅旧报告的 GREEN/YELLOW/RED。看板饼图只计数这些已有行；新报告不写，不是现行预警',
    created_at      DATETIME DEFAULT CURRENT_TIMESTAMP,
    KEY idx_assessment_user (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='评估报告';

-- 共情对话消息
CREATE TABLE IF NOT EXISTS chat_message (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id    BIGINT NOT NULL COMMENT '用户ID',
    role       VARCHAR(20) COMMENT '角色：USER/ASSISTANT',
    content    TEXT COMMENT '内容',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    KEY idx_chat_user (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='共情对话消息';

-- 风险记录（预警）
CREATE TABLE IF NOT EXISTS risk_record (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id       BIGINT NOT NULL COMMENT '用户ID',
    assessment_id BIGINT COMMENT '关联评估ID',
    batch_id VARCHAR(36),
    task_id BIGINT,
    rule_version VARCHAR(60),
    level         VARCHAR(20) COMMENT '现行预警：SAFETY/REVIEW；RED/YELLOW 仅为历史。统计待办只计数已有行',
    reason        VARCHAR(500) COMMENT '触发原因',
    status        VARCHAR(20) DEFAULT 'PENDING' COMMENT '处置状态：PENDING/REVIEWED',
    reviewer_id   BIGINT COMMENT '审核人ID',
    review_remark VARCHAR(500) COMMENT '审核备注',
    review_suggestion VARCHAR(40) NULL COMMENT '教师显式选择；旧记录不补造',
    review_version BIGINT NOT NULL DEFAULT 0 COMMENT '依据或处理记录变更版本',
    review_basis_version BIGINT NULL COMMENT '最近说明保存时的版本',
    review_updated_at DATETIME NULL COMMENT '最近处理记录保存时间',
    reviewed_at   DATETIME COMMENT '审核时间',
    created_at    DATETIME DEFAULT CURRENT_TIMESTAMP,
    KEY idx_risk_user_task_batch_status (user_id, task_id, batch_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='风险记录（预警）';

-- 可配置项（风险阈值等）
CREATE TABLE IF NOT EXISTS config_item (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    config_key   VARCHAR(100) NOT NULL UNIQUE COMMENT '配置键',
    config_value VARCHAR(200) COMMENT '配置值',
    description  VARCHAR(255) COMMENT '描述'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='可配置项';

-- 审计日志
CREATE TABLE IF NOT EXISTS audit_log (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id    BIGINT COMMENT '用户ID',
    action     VARCHAR(100) COMMENT '操作',
    detail     VARCHAR(500) COMMENT '详情',
    ip         VARCHAR(50) COMMENT '来源IP',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    KEY idx_audit_user_time (user_id, created_at),
    KEY idx_audit_time (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='审计日志';

-- 心理知识内容与不可覆盖版本（A03）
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



-- 求助资源目录（A04/S06）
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


