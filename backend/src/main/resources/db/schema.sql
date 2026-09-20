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
    role        VARCHAR(20)  NOT NULL DEFAULT 'STUDENT' COMMENT '角色：STUDENT/ADMIN',
    student_no  VARCHAR(50)  COMMENT '学号',
    phone       VARCHAR(20)  COMMENT '手机号',
    created_at  DATETIME     DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户表';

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
    scale_type  VARCHAR(20) NOT NULL COMMENT '量表类型：PHQ9/GAD7',
    answers     TEXT COMMENT '各题得分 JSON 数组，如 [0,1,2,0,...]',
    total_score INT COMMENT '总分',
    severity    VARCHAR(20) COMMENT '严重程度：NONE/MILD/MODERATE/SEVERE',
    created_at  DATETIME DEFAULT CURRENT_TIMESTAMP,
    KEY idx_scale_user (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='量表作答记录';

-- 评估报告（摘要、建议、风险等级）
CREATE TABLE IF NOT EXISTS assessment (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id         BIGINT NOT NULL COMMENT '用户ID',
    scale_record_id BIGINT COMMENT '关联的量表作答ID',
    ai_summary      TEXT COMMENT 'AI 生成的摘要',
    ai_suggestion   TEXT COMMENT 'AI 生成的建议',
    risk_level      VARCHAR(20) COMMENT '风险等级：GREEN/YELLOW/RED（由风险引擎计算，非 AI）',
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
    level         VARCHAR(20) COMMENT '风险等级：RED/YELLOW',
    reason        VARCHAR(500) COMMENT '触发原因',
    status        VARCHAR(20) DEFAULT 'PENDING' COMMENT '处置状态：PENDING/REVIEWED',
    reviewer_id   BIGINT COMMENT '审核人ID',
    review_remark VARCHAR(500) COMMENT '审核备注',
    reviewed_at   DATETIME COMMENT '审核时间',
    created_at    DATETIME DEFAULT CURRENT_TIMESTAMP,
    KEY idx_risk_user (user_id)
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
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='审计日志';
