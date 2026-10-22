-- 前置：账号管理、班级关系及 screening_batch 迁移。新建任务表，不认领或改写历史轮次。
USE student_mental;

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
