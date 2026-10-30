package com.sms.config;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ReadinessInterceptorTest {
    @RestController
    static class ExampleController {
        int calls;
        @GetMapping("/api/example")
        String example() { calls++; return "ok"; }
    }

    @Test
    void blocksBusinessHandlerUntilApplicationReady() throws Exception {
        ReadinessInterceptor readiness = new ReadinessInterceptor();
        ExampleController controller = new ExampleController();
        MockMvc mvc = MockMvcBuilders.standaloneSetup(controller).addInterceptors(readiness).build();
        mvc.perform(get("/api/example"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(header().string("Retry-After", "2"))
                .andExpect(jsonPath("$.code").value(503));
        assertEquals(0, controller.calls);
        readiness.applicationReady();
        mvc.perform(get("/api/example")).andExpect(status().isOk()).andExpect(content().string("ok"));
        assertEquals(1, controller.calls);
    }
}
