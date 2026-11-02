package com.sms.utils;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.assertj.AssertableApplicationContext;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FilterType;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 只装载 {@link EncryptionKeys}，确认 Spring 能选中带 {@code @Value} 的构造器。
 * 该类另有测试用私有构造器；若注入构造器未标 {@code @Autowired}，容器会去找不存在的无参构造器。
 */
class EncryptionKeysContextTest {

    private static final String V1 = "encryption-v1-seed-at-least-32-bytes";
    private static final String V2 = "encryption-v2-seed-at-least-32-bytes";

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(OnlyEncryptionKeys.class);

    @Test
    void primaryKeyCreatesV1Bean() {
        runner.withPropertyValues("sms.encryption.key=" + V1).run(context -> {
            assertStarted(context);
            EncryptionKeys keys = context.getBean(EncryptionKeys.class);
            assertEquals("v1", keys.activeVersion());
            String cipher = keys.encryptForUser("摘要", 3L);
            assertTrue(cipher.startsWith("v1:"));
            assertEquals("摘要", keys.decryptForUser(cipher, 3L));
        });
    }

    @Test
    void activeVersionV2UsesSecondKey() {
        runner.withPropertyValues(
                "sms.encryption.key=" + V1,
                "sms.encryption.active-version=v2",
                "sms.encryption.keys.v2=" + V2
        ).run(context -> {
            assertStarted(context);
            EncryptionKeys keys = context.getBean(EncryptionKeys.class);
            assertEquals("v2", keys.activeVersion());
            assertTrue(keys.encryptForUser("摘要", 3L).startsWith("v2:"));
        });
    }

    private static void assertStarted(AssertableApplicationContext context) {
        Throwable failure = context.getStartupFailure();
        if (failure != null) {
            throw new AssertionError("EncryptionKeys 未能作为 Bean 创建", failure);
        }
    }

    @Configuration
    @ComponentScan(
            basePackageClasses = EncryptionKeys.class,
            useDefaultFilters = false,
            includeFilters = @ComponentScan.Filter(
                    type = FilterType.ASSIGNABLE_TYPE,
                    classes = EncryptionKeys.class))
    static class OnlyEncryptionKeys {
    }
}
