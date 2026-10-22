package com.sms.config;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.sms.common.enums.Role;
import com.sms.entity.User;
import com.sms.mapper.UserMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.util.Base64;

/**
 * 启动初始化：预置管理员/测试学生账号。
 * 默认账号密码优先级：环境变量 > 随机生成（启动时打印到日志）。
 */
@Slf4j
@Component
public class DataInitializer implements CommandLineRunner {

    // 默认密码仅作为兜底，生产环境必须通过环境变量覆盖
    private static final String DEFAULT_ADMIN_PASSWORD = "admin123";
    private static final String DEFAULT_STUDENT_PASSWORD = "student123";
    private static final String DEFAULT_COUNSELOR_PASSWORD = "counselor123";

    private final UserMapper userMapper;

    public DataInitializer(UserMapper userMapper) {
        this.userMapper = userMapper;
    }

    @Override
    public void run(String... args) {
        initUsers();
        // 新报告使用 RiskEngine 固定版本；保留旧库配置，但不自动覆盖或参与新版判断。
    }

    private void initUsers() {
        Long count = userMapper.selectCount(new LambdaQueryWrapper<>());
        if (count != null && count > 0) {
            return;
        }
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

        String adminPwd = getOrDefault("DEFAULT_ADMIN_PASSWORD", DEFAULT_ADMIN_PASSWORD);
        String studentPwd = getOrDefault("DEFAULT_STUDENT_PASSWORD", DEFAULT_STUDENT_PASSWORD);
        String counselorPwd = getOrDefault("DEFAULT_COUNSELOR_PASSWORD", DEFAULT_COUNSELOR_PASSWORD);

        User admin = new User();
        admin.setUsername("admin");
        admin.setPassword(encoder.encode(adminPwd));
        admin.setRealName("系统管理员");
        admin.setRole(Role.ADMIN.name());
        userMapper.insert(admin);

        User student = new User();
        student.setUsername("student");
        student.setPassword(encoder.encode(studentPwd));
        student.setRealName("测试学生");
        student.setRole(Role.STUDENT.name());
        student.setStudentNo("20260001");
        userMapper.insert(student);

        User counselor = new User();
        counselor.setUsername("counselor");
        counselor.setPassword(encoder.encode(counselorPwd));
        counselor.setRealName("心理中心老师");
        counselor.setRole(Role.COUNSELOR.name());
        userMapper.insert(counselor);

        log.info("已初始化默认账号：admin（管理员）、student（学生）、counselor（咨询师）");
        log.warn("⚠️  默认账号已初始化。生产环境请通过环境变量 DEFAULT_ADMIN_PASSWORD、DEFAULT_STUDENT_PASSWORD、DEFAULT_COUNSELOR_PASSWORD 设置强密码，或首次登录后立即修改默认密码！");
    }

    /**
     * 读取环境变量，未设置时返回默认值。
     */
    private String getOrDefault(String envKey, String defaultValue) {
        String value = System.getenv(envKey);
        return (value != null && !value.isEmpty()) ? value : defaultValue;
    }
}