package dev.sbomwatch.common.security;

import dev.sbomwatch.common.CommonTestApp;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = CommonTestApp.class, properties = {
        "sbomwatch.security.viewer-key=viewer-key-0123456789abcdefghijklmnop",
        "sbomwatch.security.writer-key=writer-key-0123456789abcdefghijklmnop",
        "sbomwatch.security.internal-key=internal-key-0123456789abcdefghijklmn",
        "sbomwatch.security.rate-limit-per-minute=10"
})
@AutoConfigureMockMvc
class RateLimitTest {

    @Autowired
    MockMvc mvc;

    @Test
    void requestsOverTheLimitAreRefusedWithRetryAfter() throws Exception {
        for (int i = 0; i < 10; i++) {
            mvc.perform(get("/api/ping").header("X-Api-Key", SecurityRulesTest.VIEWER)).andExpect(status().isOk());
        }
        mvc.perform(get("/api/ping").header("X-Api-Key", SecurityRulesTest.VIEWER))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"));
    }
}
