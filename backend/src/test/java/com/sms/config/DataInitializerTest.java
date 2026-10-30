package com.sms.config;

import com.sms.entity.User;
import com.sms.mapper.UserMapper;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DataInitializerTest {
    private UserMapper mapper(Long count, List<User> inserted) {
        return (UserMapper) Proxy.newProxyInstance(UserMapper.class.getClassLoader(),
                new Class<?>[]{UserMapper.class}, (proxy, method, args) -> switch (method.getName()) {
                    case "selectCount" -> count;
                    case "insert" -> { inserted.add((User) args[0]); yield 1; }
                    default -> throw new UnsupportedOperationException(method.getName());
                });
    }

    private MockEnvironment configured() {
        return new MockEnvironment().withProperty("DEFAULT_ADMIN_PASSWORD", "ExampleAdmin-123")
                .withProperty("DEFAULT_STUDENT_PASSWORD", "ExampleStudent-123")
                .withProperty("DEFAULT_COUNSELOR_PASSWORD", "ExampleTeacher-123");
    }

    @Test
    void emptyDatabaseRequiresAllPasswordsBeforeAnyInsert() {
        List<User> inserted = new ArrayList<>();
        MockEnvironment env = configured().withProperty("DEFAULT_COUNSELOR_PASSWORD", "short");
        assertThrows(IllegalStateException.class, () -> new DataInitializer(mapper(0L, inserted), env).run());
        assertTrue(inserted.isEmpty());
        assertThrows(IllegalStateException.class,
                () -> new DataInitializer(mapper(0L, inserted), new MockEnvironment()).run());
        assertTrue(inserted.isEmpty());
    }

    @Test
    void emptyDatabaseUsesConfiguredPasswordsAndHashesThem() {
        List<User> inserted = new ArrayList<>();
        new DataInitializer(mapper(0L, inserted), configured()).run();
        assertEquals(3, inserted.size());
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        assertTrue(encoder.matches("ExampleAdmin-123", inserted.get(0).getPassword()));
        assertTrue(encoder.matches("ExampleStudent-123", inserted.get(1).getPassword()));
        assertTrue(encoder.matches("ExampleTeacher-123", inserted.get(2).getPassword()));
    }

    @Test
    void existingAccountsAreNotChangedOrDependentOnInitialPasswords() {
        List<User> inserted = new ArrayList<>();
        new DataInitializer(mapper(1L, inserted), new MockEnvironment()).run();
        assertTrue(inserted.isEmpty());
    }

    @Test
    void unknownAccountCountDoesNotInitialize() {
        List<User> inserted = new ArrayList<>();
        assertThrows(IllegalStateException.class,
                () -> new DataInitializer(mapper(null, inserted), configured()).run());
        assertTrue(inserted.isEmpty());
    }

    @Test
    void utf8ByteLimitIsCheckedBeforeAnyAccountIsInserted() {
        List<User> inserted = new ArrayList<>();
        MockEnvironment tooLong = configured().withProperty("DEFAULT_COUNSELOR_PASSWORD", "界".repeat(25));
        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> new DataInitializer(mapper(0L, inserted), tooLong).run());
        assertTrue(inserted.isEmpty());
        assertFalse(error.getMessage().contains("界"));
        new DataInitializer(mapper(0L, inserted),
                configured().withProperty("DEFAULT_COUNSELOR_PASSWORD", "界".repeat(24))).run();
        assertEquals(3, inserted.size());
        assertTrue(new BCryptPasswordEncoder().matches("界".repeat(24), inserted.get(2).getPassword()));
    }
}
