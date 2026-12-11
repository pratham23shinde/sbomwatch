package dev.sbomwatch.common.security;

import dev.sbomwatch.common.CommonTestApp;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = CommonTestApp.class, properties = {
        "sbomwatch.security.viewer-key=viewer-key-0123456789abcdefghijklmnop",
        "sbomwatch.security.writer-key=writer-key-0123456789abcdefghijklmnop",
        "sbomwatch.security.internal-key=internal-key-0123456789abcdefghijklmn",
        "sbomwatch.security.rate-limit-per-minute=100000"
})
@AutoConfigureMockMvc
class SecurityRulesTest {

    static final String VIEWER = "viewer-key-0123456789abcdefghijklmnop";
    static final String WRITER = "writer-key-0123456789abcdefghijklmnop";
    static final String INTERNAL = "internal-key-0123456789abcdefghijklmn";

    @Autowired
    MockMvc mvc;

    @Test
    void requestWithoutKeyIsRefusedWithAProblemBody() throws Exception {
        mvc.perform(get("/api/ping"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("Content-Type", org.hamcrest.Matchers.containsString("application/problem+json")))
                .andExpect(jsonPath("$.detail").value("A valid API key is required"));
    }

    @Test
    void wrongKeyIsRefusedTheSameWay() throws Exception {
        mvc.perform(get("/api/ping").header("X-Api-Key", "not-a-real-key-at-all-0123456789"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void viewerKeyReadsButCannotWrite() throws Exception {
        mvc.perform(get("/api/ping").header("X-Api-Key", VIEWER)).andExpect(status().isOk());
        mvc.perform(post("/api/ping").header("X-Api-Key", VIEWER)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"x\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void writerKeyReadsAndWrites() throws Exception {
        mvc.perform(get("/api/ping").header("X-Api-Key", WRITER)).andExpect(status().isOk());
        mvc.perform(post("/api/ping").header("X-Api-Key", WRITER)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"ok\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void internalKeyIsNotAnApiKey() throws Exception {
        mvc.perform(get("/api/ping").header("X-Api-Key", INTERNAL)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/ping").header("X-Internal-Key", INTERNAL)).andExpect(status().isForbidden());
    }

    @Test
    void internalEndpointsNeedTheInternalKeyOnly() throws Exception {
        mvc.perform(get("/internal/ping").header("X-Api-Key", WRITER)).andExpect(status().isForbidden());
        mvc.perform(get("/internal/ping").header("X-Internal-Key", WRITER)).andExpect(status().isUnauthorized());
        mvc.perform(get("/internal/ping").header("X-Internal-Key", INTERNAL))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content().string("internal"));
    }

    @Test
    void responsesCarryTheSecurityHeaders() throws Exception {
        mvc.perform(get("/api/ping").header("X-Api-Key", VIEWER))
                .andExpect(header().string("Content-Security-Policy",
                        org.hamcrest.Matchers.containsString("default-src 'none'")))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("Referrer-Policy", "no-referrer"))
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")));
    }

    @Test
    void unknownPathAfterAuthenticationIsNotFoundNotAStackTrace() throws Exception {
        mvc.perform(get("/api/does-not-exist").header("X-Api-Key", VIEWER))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Nothing is published at this address"));
    }

    @Test
    void malformedJsonIsABadRequestWithoutInternals() throws Exception {
        mvc.perform(post("/api/ping").header("X-Api-Key", WRITER)
                        .contentType(MediaType.APPLICATION_JSON).content("{not json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("The request body is not valid"));
    }

    @Test
    void invalidFieldsListTheProblems() throws Exception {
        mvc.perform(post("/api/ping").header("X-Api-Key", WRITER)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0]").value(org.hamcrest.Matchers.containsString("name")));
    }
}
