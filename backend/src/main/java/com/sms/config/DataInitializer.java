package com.sms.config;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.sms.common.enums.Role;
import com.sms.entity.ConfigItem;
import com.sms.entity.User;
import com.sms.mapper.ConfigItemMapper;
import com.sms.mapper.UserMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * 启动初始化：预置管理员/测试学生账号、风险阈值配置项
 */
@Slf4j
@Component
public class DataInitializer implements CommandLineRunner {

    private final UserMapper userMapper;
    private final ConfigItemMapper configItemMapper;
    private final RiskThreshold riskThreshold;

    public DataInitializer(UserMapper userMapper, ConfigItemMapper configItemMapper, RiskThreshold riskThreshold) {
        this.userMapper = userMapper;
        this.configItemMapper = configItemMapper;
        this.riskThreshold = riskThreshold;
    }

    @Override
    public void run(String... args) {
        initUsers();
        initConfig();
        riskThreshold.load();
    }

    private void initUsers() {
        Long count = userMapper.selectCount(new LambdaQueryWrapper<>());
        if (count != null && count > 0) {
            return;
        }
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        User admin = new User();
        admin.setUsername("admin");
        admin.setPassword(encoder.encode("admin123"));
        admin.setRealName("系统管理员");
        admin.setRole(Role.ADMIN.name());
        userMapper.insert(admin);

        User student = new User();
        student.setUsername("student");
        student.setPassword(encoder.encode("student123"));
        student.setRealName("测试学生");
        student.setRole(Role.STUDENT.name());
        student.setStudentNo("20260001");
        userMapper.insert(student);

        User counselor = new User();
        counselor.setUsername("counselor");
        counselor.setPassword(encoder.encode("counselor123"));
        counselor.setRealName("心理中心老师");
        counselor.setRole(Role.COUNSELOR.name());
        userMapper.insert(counselor);

        log.info("已初始化默认账号：admin/admin123（管理员）、student/student123（学生）、counselor/counselor123（咨询师）");
    }

    private void initConfig() {
        insertIfAbsent("phq9.yellow", "10", "PHQ-9 判黄阈值（>=）");
        insertIfAbsent("phq9.red", "15", "PHQ-9 判红阈值（>=）");
        insertIfAbsent("gad7.yellow", "10", "GAD-7 判黄阈值（>=）");
        insertIfAbsent("gad7.red", "15", "GAD-7 判红阈值（>=）");
        insertIfAbsent("crisis.q9", "2", "PHQ-9 第9题（自伤意念）危机阈值（>=）");
    }

    private void insertIfAbsent(String key, String value, String desc) {
        Long exists = configItemMapper.selectCount(
                new LambdaQueryWrapper<ConfigItem>().eq(ConfigItem::getConfigKey, key));
        if (exists == null || exists == 0) {
            ConfigItem item = new ConfigItem();
            item.setConfigKey(key);
            item.setConfigValue(value);
            item.setDescription(desc);
            configItemMapper.insert(item);
        }
    }
}

