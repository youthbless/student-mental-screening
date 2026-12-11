package com.sms.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.env.Environment;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import java.nio.charset.StandardCharsets;

/**
 * 启动时校验关键安全配置，防止使用弱默认值运行。
 * 校验规则：
 * 1. JWT_SECRET 非空白且 UTF-8 长度至少 32 字节
 * 2. sms.encryption.key 非空白且 UTF-8 长度至少 32 字节
 * 3. JWT_SECRET 与 ENCRYPTION_KEY 不能相同（密钥分离原则）
 * 4. 当 LLM_PROVIDER=doubao 时，DOUBAO_API_KEY 不能为空
 */
@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class StartupConfigValidator implements CommandLineRunner {

    private final Environment env;

    public StartupConfigValidator(Environment env) {
        this.env = env;
    }

    @Override
    public void run(String... args) {
        validateJwtSecret();
        validateEncryptionKey();
        validateKeySeparation();
        validateEncryptionVersions();
        validateDbPassword();
        validateApiKey();
    }

    private void validateJwtSecret() {
        String secret = env.getProperty("jwt.secret");
        if (secret == null || secret.isBlank()) {
            log.error("================================================================");
            log.error("  安全校验失败: jwt.secret 未配置！");
            log.error("  请通过 JWT_SECRET 环境变量设置强随机密钥（至少 32 字节）。");
            log.error("  生成命令: openssl rand -base64 32");
            log.error("================================================================");
            throw new IllegalStateException("jwt.secret 未配置，启动终止。请设置 JWT_SECRET 环境变量。");
        }
        if (secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("jwt.secret 的 UTF-8 长度不足 32 字节，启动终止。");
        }
        log.info("安全校验通过: jwt.secret 已配置");
    }

    private void validateEncryptionKey() {
        String key = env.getProperty("sms.encryption.key");
        if (key == null || key.isBlank()) {
            log.error("================================================================");
            log.error("  安全校验失败: sms.encryption.key 未配置！");
            log.error("  请通过 ENCRYPTION_KEY 环境变量设置独立的加密密钥（至少 32 字节）。");
            log.error("  生成命令: openssl rand -base64 32");
            log.error("================================================================");
            throw new IllegalStateException("sms.encryption.key 未配置，启动终止。请设置 ENCRYPTION_KEY 环境变量。");
        }
        if (key.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("sms.encryption.key 的 UTF-8 长度不足 32 字节，启动终止；已有加密数据应先规划密钥恢复。");
        }
        log.info("安全校验通过: sms.encryption.key 已配置");
    }

    /**
     * 校验 JWT_SECRET 与 ENCRYPTION_KEY 不能相同。
     * 密钥分离原则：不同用途使用独立密钥，避免一个泄露导致全盘崩溃。
     */
    private void validateKeySeparation() {
        String jwtSecret = env.getProperty("jwt.secret");
        String encryptionKey = env.getProperty("sms.encryption.key");
        if (jwtSecret != null && jwtSecret.equals(encryptionKey)) {
            log.error("================================================================");
            log.error("  安全校验失败: jwt.secret 与 sms.encryption.key 相同！");
            log.error("  请为两者分别生成独立的随机密钥。");
            log.error("================================================================");
            throw new IllegalStateException("jwt.secret 与 sms.encryption.key 不能相同，启动终止。");
        }
        log.info("安全校验通过: 密钥分离检查通过");
    }

    /**
     * v1 始终是 ENCRYPTION_KEY。启用 v2 时必须另有 ENCRYPTION_KEY_V2，且不能删掉 v1。
     */
    private void validateEncryptionVersions() {
        String active = env.getProperty("sms.encryption.active-version", "v1");
        if (active == null || !active.matches("v\\d+")) {
            throw new IllegalStateException("sms.encryption.active-version 必须形如 v1 或 v2，启动终止。");
        }
        String v2 = env.getProperty("sms.encryption.keys.v2");
        if (v2 != null && !v2.isBlank() && v2.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("ENCRYPTION_KEY_V2 的 UTF-8 长度不足 32 字节，启动终止。");
        }
        if ("v1".equals(active)) {
            return;
        }
        if (!"v2".equals(active) || v2 == null || v2.isBlank()) {
            throw new IllegalStateException("ENCRYPTION_ACTIVE_VERSION 不是 v1 时必须配置不少于 32 字节的 ENCRYPTION_KEY_V2，且保留 ENCRYPTION_KEY 作为 v1。启动终止。");
        }
        String jwtSecret = env.getProperty("jwt.secret");
        if (v2.equals(jwtSecret)) {
            throw new IllegalStateException("ENCRYPTION_KEY_V2 不能与 jwt.secret 相同，启动终止。");
        }
        String v1 = env.getProperty("sms.encryption.key");
        if (v2.equals(v1)) {
            throw new IllegalStateException("ENCRYPTION_KEY_V2 不能与 ENCRYPTION_KEY（v1）相同，否则没有实际更换密钥。启动终止。");
        }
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
            // 仅显示固定长度的掩码，避免短 Key 被完整暴露
            log.info("LLM 配置校验通过: provider={}, api-key=***", provider);
        }
    }

    private void validateDbPassword() {
        String dbPassword = env.getProperty("spring.datasource.password");
        if (dbPassword == null || dbPassword.isEmpty()) {
            log.error("================================================================");
            log.error("  安全校验失败: 数据库密码未配置！");
            log.error("  请通过 DB_PASSWORD 环境变量设置数据库密码。");
            log.error("================================================================");
            throw new IllegalStateException("spring.datasource.password 未配置，启动终止。请设置 DB_PASSWORD 环境变量。");
        }
        if ("123456".equals(dbPassword) || "root".equals(dbPassword) || "password".equals(dbPassword)) {
            log.warn("================================================================");
            log.warn("  安全警告: 数据库密码过于简单，建议更换为强密码。");
            log.warn("================================================================");
        }
        log.info("安全校验通过: 数据库密码已配置");
    }
}
