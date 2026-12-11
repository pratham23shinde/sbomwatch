package dev.sbomwatch.advisory.web;

import dev.sbomwatch.advisory.AdvisoryServiceApplication;
import dev.sbomwatch.advisory.client.InventoryNotifier;
import dev.sbomwatch.advisory.model.Ecosystem;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = AdvisoryServiceApplication.class, properties = {
        "sbomwatch.security.viewer-key=viewer-key-0123456789abcdefghijklmnop",
        "sbomwatch.security.writer-key=writer-key-0123456789abcdefghijklmnop",
        "sbomwatch.security.internal-key=internal-key-0123456789abcdefghijklmn",
        "sbomwatch.security.rate-limit-per-minute=100000"
})
@AutoConfigureMockMvc
class AdvisoryApiTest {

    static final String VIEWER = "viewer-key-0123456789abcdefghijklmnop";
    static final String WRITER = "writer-key-0123456789abcdefghijklmnop";
    static final String INTERNAL = "internal-key-0123456789abcdefghijklmn";

    @Autowired
    MockMvc mvc;

    @MockitoBean
    InventoryNotifier notifier;

    @Test
    void viewerCanListAndFilterAdvisories() throws Exception {
        mvc.perform(get("/api/advisories").header("X-Api-Key", VIEWER).param("ecosystem", "NPM"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(org.hamcrest.Matchers.greaterThanOrEqualTo(3)))
                .andExpect(jsonPath("$.items[*].ecosystem", org.hamcrest.Matchers.everyItem(org.hamcrest.Matchers.equalTo("NPM"))));
    }

    @Test
    void listIsRefusedWithoutAKey() throws Exception {
        mvc.perform(get("/api/advisories")).andExpect(status().isUnauthorized());
    }

    @Test
    void pageSizeIsCapped() throws Exception {
        mvc.perform(get("/api/advisories").header("X-Api-Key", VIEWER).param("size", "500"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void oneAdvisoryByIdAndUnknownIdsAreNotFound() throws Exception {
        mvc.perform(get("/api/advisories/CVE-2021-44228").header("X-Api-Key", VIEWER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.severity").value("CRITICAL"));
        mvc.perform(get("/api/advisories/CVE-1999-0001").header("X-Api-Key", VIEWER))
                .andExpect(status().isNotFound());
    }

    @Test
    void malformedIdIsRejectedBeforeTheLookup() throws Exception {
        mvc.perform(get("/api/advisories/..%2Fsecrets").header("X-Api-Key", VIEWER))
                .andExpect(status().isBadRequest());
    }

    @Test
    void viewerCannotAddAdvisories() throws Exception {
        mvc.perform(post("/api/advisories").header("X-Api-Key", VIEWER)
                        .contentType(MediaType.APPLICATION_JSON).content(validBody("CVE-2024-7000")))
                .andExpect(status().isForbidden());
    }

    @Test
    void writerAddsAnAdvisoryAndInventoryIsToldOnce() throws Exception {
        mvc.perform(post("/api/advisories").header("X-Api-Key", WRITER)
                        .contentType(MediaType.APPLICATION_JSON).content(validBody("CVE-2024-7001")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.packageName").value("example-lib"));
        verify(notifier).packageChanged(Ecosystem.NPM, "example-lib");
    }

    @Test
    void duplicateAdvisoryIsAConflict() throws Exception {
        mvc.perform(post("/api/advisories").header("X-Api-Key", WRITER)
                        .contentType(MediaType.APPLICATION_JSON).content(validBody("CVE-2024-7002")))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/advisories").header("X-Api-Key", WRITER)
                        .contentType(MediaType.APPLICATION_JSON).content(validBody("CVE-2024-7002")))
                .andExpect(status().isConflict());
    }

    @Test
    void plainHttpReferenceIsRefused() throws Exception {
        String body = validBody("CVE-2024-7003").replace("https://", "http://");
        mvc.perform(post("/api/advisories").header("X-Api-Key", WRITER)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
        verify(notifier, never()).packageChanged(any(), anyString());
    }

    @Test
    void matchIsInternalOnly() throws Exception {
        String body = "{\"packages\":[{\"ecosystem\":\"MAVEN\",\"name\":\"org.apache.logging.log4j:log4j-core\",\"version\":\"2.14.1\"}]}";
        mvc.perform(post("/internal/match").header("X-Api-Key", WRITER)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());
        mvc.perform(post("/internal/match").header("X-Internal-Key", INTERNAL)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.matches[0].advisoryId").value("CVE-2021-44228"))
                .andExpect(jsonPath("$.matches[0].fixedVersion").value("2.15.0"));
    }

    @Test
    void matchRejectsOversizedAndMalformedInput() throws Exception {
        mvc.perform(post("/internal/match").header("X-Internal-Key", INTERNAL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"packages\":[{\"ecosystem\":\"COBOL\",\"name\":\"x\",\"version\":\"1\"}]}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/internal/match").header("X-Internal-Key", INTERNAL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"packages\":[{\"ecosystem\":\"NPM\",\"name\":\"x\",\"version\":\"1 OR 1=1\"}]}"))
                .andExpect(status().isBadRequest());
    }

    static String validBody(String id) {
        return """
                {"id":"%s","ecosystem":"NPM","packageName":"example-lib",
                 "affected":[{"introduced":"0","fixed":"2.0.0"}],
                 "severity":"HIGH","summary":"Example issue for tests.",
                 "referenceUrl":"https://nvd.nist.gov/vuln/detail/%s"}
                """.formatted(id, id);
    }
}
