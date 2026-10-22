-- A02 班级与师生关系；MySQL 8.0。已有库须先完成 A01 账号迁移，备份并停止旧应用。
-- 只新建关系表，不给已有学生自动分班，不修改账号、密码、报告及聊天数据。
USE student_mental;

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

-- 两条 CREATE 分别提交；异常中断后可重跑以补建缺失表。
-- IF NOT EXISTS 不会修复已有同名但结构不一致的表，升级后须检查表结构。
