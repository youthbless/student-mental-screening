package com.sms.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.MutablePropertySources;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * 自动加载项目根目录 .env 文件中的环境变量。
 * 在 Spring Boot 启动早期阶段执行，确保 ${...} 占位符能正确解析。
 */
@Slf4j
public class DotenvEnvironmentPostProcessor implements EnvironmentPostProcessor {

    private static final String[] ENV_LOCATIONS = {
            System.getProperty("user.dir") + "/.env",
            new File(System.getProperty("user.dir")).getParent() + "/.env"
    };

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        Map<String, Object> envMap = new HashMap<>();
        for (String location : ENV_LOCATIONS) {
            File file = new File(location);
            if (file.exists()) {
                try (InputStream is = new FileInputStream(file)) {
                    java.util.Properties props = new java.util.Properties();
                    props.load(is);
                    props.forEach((k, v) -> envMap.put(k.toString(), v.toString()));
                } catch (Exception e) {
                    log.warn("无法读取 .env 文件 {}: {}", location, e.getMessage());
                }
                break;
            }
        }
        if (!envMap.isEmpty()) {
            MutablePropertySources sources = environment.getPropertySources();
            // 添加到最高优先级，但低于系统环境变量
            if (sources.contains("systemEnvironment")) {
                sources.addAfter("systemEnvironment", new MapPropertySource("dotenv", envMap));
            } else {
                sources.addFirst(new MapPropertySource("dotenv", envMap));
            }
        }
    }
}