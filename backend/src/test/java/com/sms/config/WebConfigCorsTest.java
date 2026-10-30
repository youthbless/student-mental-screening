package com.sms.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;

import java.io.IOException;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class WebConfigCorsTest {
    private CorsConfiguration configuration(String override) throws IOException {
        MockEnvironment environment = new MockEnvironment();
        if (override != null) environment.setProperty("CORS_ORIGINS", override);
        new YamlPropertySourceLoader().load("application", new ClassPathResource("application.yml"))
                .forEach(environment.getPropertySources()::addLast);
        ExposedCorsRegistry registry = new ExposedCorsRegistry();
        new WebConfig(null, null, environment.getProperty("sms.cors.origins"))
                .addCorsMappings(registry);
        return registry.configurations().get("/**");
    }

    @Test
    void defaultAllowsOnlyConfiguredDevelopmentPorts() throws IOException {
        CorsConfiguration cors = configuration(null);
        assertEquals("http://localhost:5173", cors.checkOrigin("http://localhost:5173"));
        assertEquals("http://127.0.0.1:5173", cors.checkOrigin("http://127.0.0.1:5173"));
        assertNull(cors.checkOrigin("http://localhost:15185"));
        assertNull(cors.checkOrigin("http://127.0.0.1:15185"));
        assertNull(cors.checkOrigin("http://example.com:15185"));
        assertEquals(Boolean.TRUE, cors.getAllowCredentials());
    }

    @Test
    void environmentOverrideRestrictsOriginsToConfiguredValue() throws IOException {
        CorsConfiguration cors = configuration("https://school.example");
        assertEquals("https://school.example", cors.checkOrigin("https://school.example"));
        assertNull(cors.checkOrigin("http://localhost:15185"));
        assertNull(cors.checkOrigin("http://127.0.0.1:15185"));
    }

    private static class ExposedCorsRegistry extends CorsRegistry {
        Map<String, CorsConfiguration> configurations() {
            return getCorsConfigurations();
        }
    }
}
