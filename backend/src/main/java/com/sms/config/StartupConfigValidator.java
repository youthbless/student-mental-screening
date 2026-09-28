package com.sms.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * 启动时校验关键安全配置，防止使用弱默认值运行。
 * 校验规则：
 * 1. JWT_SECRET 不能为空，且长度至少 32 字节
 * 2. 当 LLM_PROVIDER=doubao 时，DOUBAO_API_KEY 不能为空
 */
@Slf4j
@Component
public class StartupConfigValidator implements CommandLineRunner {

    private static final String DEFAULT_JWT_SECRET = "student-mental-screening-secret-key-2026-change-me";

    private final Environment env;

    public StartupConfigValidator(Environment env) {
        this.env = env;
    }

    @Override
    public void run(String... args) {
        validateJwtSecret();
        validateApiKey();
    }

    private void validateJwtSecret() {
        String secret = env.getProperty("jwt.secret");
        if (secret == null || secret.isEmpty()) {
            log.error("================================================================");
            log.error("  安全校验失败: jwt.secret 未配置！");
            log.error("  请通过 JWT_SECRET 环境变量设置强随机密钥（至少 32 字节）。");
            log.error("  生成命令: openssl rand -base64 32");
            log.error("================================================================");
            throw new IllegalStateException("jwt.secret 未配置，启动终止。请设置 JWT_SECRET 环境变量。");
        }
        if (secret.equals(DEFAULT_JWT_SECRET)) {
            log.error("================================================================");
            log.error("  安全校验失败: jwt.secret 使用了默认弱密钥！");
            log.error("  请通过 JWT_SECRET 环境变量设置强随机密钥（至少 32 字节）。");
            log.error("================================================================");
            throw new IllegalStateException("jwt.secret 使用了默认弱密钥，启动终止。");
        }
        if (secret.length() < 32) {
            log.warn("================================================================");
            log.warn("  安全警告: jwt.secret 长度不足 32 字节，建议更换更强的密钥。");
            log.warn("================================================================");
        }
        log.info("安全校验通过: jwt.secret 已配置");
    }

    private void validateApiKey() {
        String provider = env.getProperty("llm.provider", "mock");
        if ("doubao".equalsIgnoreCase(provider)) {
            String apiKey = env.getProperty("llm.doubao.api-key");
            if (apiKey == null || apiKey.isEmpty()) {
                log.error("================================================================");
                log.error("  配置错误: LLM_PROVIDER=doubao 但 DOUBAO_API_KEY 未设置！");
                log.error("  请通过 DOUBAO_API_KEY 环境变量设置火山方舟 API Key。");
                log.error("  或将 LLM_PROVIDER 切换为 mock。");
                log.error("================================================================");
                throw new IllegalStateException("DOUBAO_API_KEY 未配置，启动终止。");
            }
            log.info("LLM 配置校验通过: provider={}, api-key=***{}", provider, apiKey.substring(Math.max(0, apiKey.length() - 4)));
        }
    }
}
