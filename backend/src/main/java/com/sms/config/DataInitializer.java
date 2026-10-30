package com.sms.config;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.sms.common.enums.Role;
import com.sms.entity.User;
import com.sms.mapper.UserMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.core.env.Environment;
import org.springframework.transaction.annotation.Transactional;
import java.nio.charset.StandardCharsets;

/**
 * 启动初始化：预置管理员/测试学生账号。
 * 空账号库首次初始化时必须显式配置三个初始密码，不输出密码。
 */
@Slf4j
@Component
public class DataInitializer implements CommandLineRunner {

    private final UserMapper userMapper;
    private final Environment environment;

    public DataInitializer(UserMapper userMapper, Environment environment) {
        this.userMapper = userMapper;
        this.environment = environment;
    }

    @Override
    @Transactional
    public void run(String... args) {
        initUsers();
        // 新报告使用 RiskEngine 固定版本；保留旧库配置，但不自动覆盖或参与新版判断。
    }

    private void initUsers() {
        Long count = userMapper.selectCount(new LambdaQueryWrapper<>());
        if (count == null) {
            throw new IllegalStateException("无法确定账号表状态，已停止初始化");
        }
        if (count > 0) {
            return;
        }
        String adminPwd = requiredPassword("DEFAULT_ADMIN_PASSWORD");
        String studentPwd = requiredPassword("DEFAULT_STUDENT_PASSWORD");
        String counselorPwd = requiredPassword("DEFAULT_COUNSELOR_PASSWORD");
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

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
        log.warn("演示账号已初始化，请限制访问并停用不需要的账号。");
    }

    /**
     * 使用 Spring 环境，以支持环境变量和项目的 .env 加载方式。
     */
    private String requiredPassword(String key) {
        String value = environment.getProperty(key);
        if (value == null || value.isBlank() || value.length() < 8 || value.length() > 64
                || value.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalStateException("空账号库初始化需要配置 " + key + "，密码须为 8–64 个字符，UTF-8 编码不超过 72 字节");
        }
        return value;
    }
}
