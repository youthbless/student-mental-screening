package com.sms.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * LLM 配置（对应 application.yml 的 llm 段）
 */
@Data
@Component
@ConfigurationProperties(prefix = "llm")
public class LlmProperties {

    /** mock / doubao */
    private String provider = "mock";

    private Doubao doubao = new Doubao();

    @Data
    public static class Doubao {
        private String apiKey = "";
        private String model = "doubao-seed-evolving";
        private String endpoint = "https://ark.cn-beijing.volces.com/api/v3/chat/completions";
        private int timeoutMs = 30000;
    }
}
