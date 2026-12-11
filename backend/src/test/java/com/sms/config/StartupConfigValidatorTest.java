package com.sms.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.junit.jupiter.api.Assertions.*;

class StartupConfigValidatorTest {
    private MockEnvironment valid() {
        return new MockEnvironment().withProperty("jwt.secret", "j".repeat(32))
                .withProperty("sms.encryption.key", "e".repeat(32))
                .withProperty("spring.datasource.password", "example-db-password")
                .withProperty("llm.provider", "mock");
    }

    @Test
    void rejectsShortOrBlankKeysWithoutPrintingTheirValues() {
        for (String property : new String[]{"jwt.secret", "sms.encryption.key"}) {
            for (String invalid : new String[]{"x".repeat(31), " ".repeat(32), ""}) {
                IllegalStateException error = assertThrows(IllegalStateException.class,
                        () -> new StartupConfigValidator(valid().withProperty(property, invalid)).run());
                if (!invalid.isBlank()) assertFalse(error.getMessage().contains(invalid));
            }
        }
    }

    @Test
    void countsUtf8BytesAndAcceptsBoundary() {
        assertDoesNotThrow(() -> new StartupConfigValidator(valid().withProperty("jwt.secret", "界".repeat(11))).run());
        assertThrows(IllegalStateException.class,
                () -> new StartupConfigValidator(valid().withProperty("jwt.secret", "界".repeat(10))).run());
        assertDoesNotThrow(() -> new StartupConfigValidator(valid()).run());
    }

    @Test
    void v2CannotReuseTheV1Key() {
        String same = assertThrows(IllegalStateException.class, () -> new StartupConfigValidator(valid()
                .withProperty("sms.encryption.active-version", "v2")
                .withProperty("sms.encryption.keys.v2", "e".repeat(32))).run()).getMessage();
        assertFalse(same.contains("e".repeat(32)));
    }

    @Test
    void rejectsIdenticalKeys() {
        assertThrows(IllegalStateException.class,
                () -> new StartupConfigValidator(valid().withProperty("sms.encryption.key", "j".repeat(32))).run());
    }

    @Test
    void v2RequiresItsOwnKeyAndDoesNotEchoTheValue() {
        assertDoesNotThrow(() -> new StartupConfigValidator(valid()
                .withProperty("sms.encryption.active-version", "v2")
                .withProperty("sms.encryption.keys.v2", "v".repeat(32))).run());
        IllegalStateException missing = assertThrows(IllegalStateException.class,
                () -> new StartupConfigValidator(valid().withProperty("sms.encryption.active-version", "v2")).run());
        assertFalse(missing.getMessage().contains("e".repeat(32)));
        String shortKey = "v".repeat(31);
        IllegalStateException tooShort = assertThrows(IllegalStateException.class,
                () -> new StartupConfigValidator(valid().withProperty("sms.encryption.keys.v2", shortKey)).run());
        assertFalse(tooShort.getMessage().contains(shortKey));
    }

    @Test
    void rejectsMissingDatabasePasswordAndMissingRealModelKey() {
        assertThrows(IllegalStateException.class,
                () -> new StartupConfigValidator(valid().withProperty("spring.datasource.password", "")).run());
        assertThrows(IllegalStateException.class,
                () -> new StartupConfigValidator(valid().withProperty("llm.provider", "doubao")).run());
    }
}
