-- A01 账号管理增量迁移；MySQL 8.0，执行前备份并停止旧版应用。
-- 仅执行一次；新数据库使用 schema.sql，无需执行本脚本。
-- 预检：以下查询应返回空集；若有重复学号，应先核实并人工处理，禁止自动删除账号。
-- SELECT student_no, COUNT(*) FROM sys_user WHERE student_no IS NOT NULL
-- GROUP BY student_no HAVING COUNT(*) > 1;
USE student_mental;

ALTER TABLE sys_user
    ADD COLUMN enabled TINYINT(1) NOT NULL DEFAULT 1 COMMENT '账号是否启用',
    ADD COLUMN token_version BIGINT NOT NULL DEFAULT 0 COMMENT '登录会话版本',
    ADD UNIQUE KEY uk_user_student_no (student_no);

-- 保留全部账号、角色、密码及历史数据。既有账号默认启用，会话版本为 0。
-- 旧 JWT 不含 tokenVersion，升级后需重新登录；不自动转换 COUNSELOR 角色值。
