package dev.sbomwatch.inventory.web;

import com.jayway.jsonpath.JsonPath;
import dev.sbomwatch.common.web.ApiException;
import dev.sbomwatch.inventory.InventoryServiceApplication;
import dev.sbomwatch.inventory.client.AdvisoryClient;
import dev.sbomwatch.inventory.parse.ParsedComponent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = InventoryServiceApplication.class, properties = {
        "sbomwatch.security.viewer-key=viewer-key-0123456789abcdefghijklmnop",
        "sbomwatch.security.writer-key=writer-key-0123456789abcdefghijklmnop",
        "sbomwatch.security.internal-key=internal-key-0123456789abcdefghijklmn",
        "sbomwatch.security.rate-limit-per-minute=100000",
        "spring.datasource.url=jdbc:h2:mem:inventory-api-test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1"
})
@AutoConfigureMockMvc
class InventoryApiTest {

    static final String VIEWER = "viewer-key-0123456789abcdefghijklmnop";
    static final String WRITER = "writer-key-0123456789abcdefghijklmnop";
    static final String INTERNAL = "internal-key-0123456789abcdefghijklmn";
    static final String LOG4J = "org.apache.logging.log4j:log4j-core";

    /** Which package versions the fake advisory service currently reports as vulnerable, as "ECOSYSTEM|name|version". */
    static final Set<String> VULNERABLE = ConcurrentHashMap.newKeySet();

    @Autowired
    MockMvc mvc;

    @MockitoBean
    AdvisoryClient advisories;

    @BeforeEach
    void fakeAdvisoryService() {
        VULNERABLE.clear();
        VULNERABLE.add("MAVEN|" + LOG4J + "|2.14.1");
        VULNERABLE.add("NPM|lodash|4.17.20");
        when(advisories.match(anyList())).thenAnswer(inv -> answer(inv.getArgument(0)));
    }

    static List<AdvisoryClient.Advisory> answer(List<ParsedComponent> components) {
        return components.stream()
                .filter(c -> VULNERABLE.contains(c.ecosystem().name() + "|" + c.name() + "|" + c.version()))
                .map(c -> c.ecosystem().name().equals("MAVEN")
                        ? new AdvisoryClient.Advisory("MAVEN", c.name(), c.version(), "CVE-2021-44228", "CRITICAL",
                        "2.15.0", "Fake log4j advisory for tests.", "https://nvd.nist.gov/vuln/detail/CVE-2021-44228")
                        : new AdvisoryClient.Advisory("NPM", c.name(), c.version(), "CVE-2021-23337", "HIGH",
                        "4.17.21", "Fake lodash advisory for tests.", "https://nvd.nist.gov/vuln/detail/CVE-2021-23337"))
                .toList();
    }

    static String pom(String log4jVersion) {
        return """
                <project><groupId>shop</groupId><artifactId>api</artifactId><version>1.0.0</version>
                <properties><log4j.version>%s</log4j.version></properties>
                <dependencies><dependency><groupId>org.apache.logging.log4j</groupId>
                <artifactId>log4j-core</artifactId><version>${log4j.version}</version></dependency></dependencies>
                </project>
                """.formatted(log4jVersion);
    }

    static final String LOCK_WITH_LODASH = "{\"lockfileVersion\":3,\"packages\":{\"node_modules/lodash\":{\"version\":\"4.17.20\"}}}";

    private String createService(String prefix) throws Exception {
        String name = prefix + "-" + UUID.randomUUID().toString().substring(0, 8);
        MvcResult result = mvc.perform(post("/api/services").header("X-Api-Key", WRITER)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + name + "\",\"owner\":\"Payments team\",\"tier\":\"CRITICAL\"}"))
                .andExpect(status().isCreated()).andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.id");
    }

    private MvcResult upload(String serviceId, String filename, byte[] content) throws Exception {
        return mvc.perform(multipart("/api/services/" + serviceId + "/snapshots")
                        .file(new MockMultipartFile("file", filename, "application/octet-stream", content))
                        .header("X-Api-Key", WRITER))
                .andReturn();
    }

    private static byte[] utf8(String s) {
        return s.getBytes(StandardCharsets.UTF_8);
    }

    @Test
    void readsNeedAKeyAndWritesNeedTheWriterKey() throws Exception {
        mvc.perform(get("/api/services")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/services").header("X-Api-Key", VIEWER)).andExpect(status().isOk());
        mvc.perform(post("/api/services").header("X-Api-Key", VIEWER)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"nope-svc\",\"owner\":\"x\",\"tier\":\"STANDARD\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void serviceNamesAreValidatedAndUnique() throws Exception {
        mvc.perform(post("/api/services").header("X-Api-Key", WRITER)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Bad Name!\",\"owner\":\"x\",\"tier\":\"STANDARD\"}"))
                .andExpect(status().isBadRequest());
        String name = "unique-" + UUID.randomUUID().toString().substring(0, 6);
        String body = "{\"name\":\"" + name + "\",\"owner\":\"Team\",\"tier\":\"STANDARD\"}";
        mvc.perform(post("/api/services").header("X-Api-Key", WRITER).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/services").header("X-Api-Key", WRITER).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict());
    }

    @Test
    void uploadingAVulnerableManifestOpensAnExposureWithItsAdvisory() throws Exception {
        String id = createService("checkout");
        MvcResult result = upload(id, "pom.xml", utf8(pom("2.14.1")));
        assertThat(result.getResponse().getStatus()).isEqualTo(201);
        assertThat(JsonPath.<Integer>read(result.getResponse().getContentAsString(), "$.exposuresOpened")).isEqualTo(1);

        mvc.perform(get("/api/services/" + id + "/exposures").header("X-Api-Key", VIEWER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].status").value("OPEN"))
                .andExpect(jsonPath("$.items[0].severity").value("CRITICAL"))
                .andExpect(jsonPath("$.items[0].advisoryId").value("CVE-2021-44228"))
                .andExpect(jsonPath("$.items[0].fixedVersion").value("2.15.0"))
                .andExpect(jsonPath("$.items[0].packageName").value(LOG4J));
    }

    @Test
    void reuploadingTheSameManifestStillReportsTheOpenExposures() throws Exception {
        String id = createService("steady");
        upload(id, "pom.xml", utf8(pom("2.14.1")));
        MvcResult again = upload(id, "pom.xml", utf8(pom("2.14.1")));
        assertThat(JsonPath.<Integer>read(again.getResponse().getContentAsString(), "$.exposuresOpened")).isZero();
        assertThat(JsonPath.<Integer>read(again.getResponse().getContentAsString(), "$.openExposures")).isEqualTo(1);
    }

    @Test
    void aNewSnapshotWithoutTheVulnerableVersionResolvesTheExposure() throws Exception {
        String id = createService("payments");
        upload(id, "pom.xml", utf8(pom("2.14.1")));
        upload(id, "pom.xml", utf8(pom("2.17.2")));

        mvc.perform(get("/api/services/" + id + "/exposures").header("X-Api-Key", VIEWER))
                .andExpect(jsonPath("$.items[0].status").value("RESOLVED"));
        mvc.perform(get("/api/services/" + id + "/snapshots").header("X-Api-Key", VIEWER))
                .andExpect(jsonPath("$[0].active").value(true))
                .andExpect(jsonPath("$[1].active").value(false));
    }

    @Test
    void acknowledgementNeedsAReasonAndSurvivesARescanOfTheSameVersion() throws Exception {
        String id = createService("ledger");
        upload(id, "pom.xml", utf8(pom("2.14.1")));
        String exposureId = JsonPath.read(mvc.perform(get("/api/services/" + id + "/exposures")
                .header("X-Api-Key", VIEWER)).andReturn().getResponse().getContentAsString(), "$.items[0].id");

        mvc.perform(post("/api/exposures/" + exposureId + "/acknowledge").header("X-Api-Key", WRITER)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"by\":\"Asha\",\"reason\":\"short\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/exposures/" + exposureId + "/acknowledge").header("X-Api-Key", WRITER)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"by\":\"Asha\",\"reason\":\"Behind the internal network only, patch next sprint\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACKNOWLEDGED"))
                .andExpect(jsonPath("$.decidedBy").value("Asha"));
        mvc.perform(post("/api/exposures/" + exposureId + "/acknowledge").header("X-Api-Key", WRITER)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"by\":\"Asha\",\"reason\":\"Second time should not be allowed\"}"))
                .andExpect(status().isConflict());

        upload(id, "pom.xml", utf8(pom("2.14.1")));
        mvc.perform(get("/api/exposures/" + exposureId).header("X-Api-Key", VIEWER)).andExpect(status().isNotFound());
        mvc.perform(get("/api/services/" + id + "/exposures").header("X-Api-Key", VIEWER))
                .andExpect(jsonPath("$.items[0].status").value("ACKNOWLEDGED"));

        mvc.perform(post("/api/exposures/" + exposureId + "/reopen").header("X-Api-Key", WRITER)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"by\":\"Asha\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OPEN"));
    }

    @Test
    void emptyUnsupportedAndOversizedUploadsAreRefused() throws Exception {
        String id = createService("refuse");
        assertThat(upload(id, "pom.xml", new byte[0]).getResponse().getStatus()).isEqualTo(400);
        assertThat(upload(id, "notes.txt", utf8("hello there")).getResponse().getStatus()).isEqualTo(415);
        byte[] huge = new byte[2 * 1024 * 1024 + 1];
        java.util.Arrays.fill(huge, (byte) 'x');
        assertThat(upload(id, "huge.txt", huge).getResponse().getStatus()).isEqualTo(413);
    }

    @Test
    void whenTheAdvisoryServiceIsDownNothingIsStored() throws Exception {
        String id = createService("offline");
        when(advisories.match(anyList())).thenThrow(new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "down"));
        assertThat(upload(id, "pom.xml", utf8(pom("2.14.1"))).getResponse().getStatus()).isEqualTo(503);
        mvc.perform(get("/api/services/" + id + "/snapshots").header("X-Api-Key", VIEWER))
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void anAdvisoryChangeRechecksEveryServiceThatShipsThePackage() throws Exception {
        String id = createService("cart");
        VULNERABLE.remove("NPM|lodash|4.17.20");
        upload(id, "package-lock.json", utf8(LOCK_WITH_LODASH));
        mvc.perform(get("/api/services/" + id + "/exposures").header("X-Api-Key", VIEWER))
                .andExpect(jsonPath("$.items.length()").value(0));

        VULNERABLE.add("NPM|lodash|4.17.20");
        mvc.perform(post("/internal/advisories/changed").header("X-Internal-Key", INTERNAL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ecosystem\":\"NPM\",\"packageName\":\"Lodash\"}"))
                .andExpect(status().isAccepted());
        mvc.perform(get("/api/services/" + id + "/exposures").header("X-Api-Key", VIEWER))
                .andExpect(jsonPath("$.items[0].advisoryId").value("CVE-2021-23337"))
                .andExpect(jsonPath("$.items[0].status").value("OPEN"));
    }

    @Test
    void theInternalEndpointIsNotOpenToWriters() throws Exception {
        mvc.perform(post("/internal/advisories/changed").header("X-Api-Key", WRITER)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ecosystem\":\"NPM\",\"packageName\":\"lodash\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/internal/advisories/changed").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ecosystem\":\"NPM\",\"packageName\":\"lodash\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void blastRadiusListsEveryServiceShippingTheAdvisory() throws Exception {
        String a = createService("blast-a");
        String b = createService("blast-b");
        upload(a, "pom.xml", utf8(pom("2.14.1")));
        upload(b, "pom.xml", utf8(pom("2.14.1")));
        mvc.perform(get("/api/blast-radius/CVE-2021-44228").header("X-Api-Key", VIEWER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].serviceName", org.hamcrest.Matchers.hasItems(
                        org.hamcrest.Matchers.startsWith("blast-a"), org.hamcrest.Matchers.startsWith("blast-b"))));
        mvc.perform(get("/api/blast-radius/not-an-id").header("X-Api-Key", VIEWER)).andExpect(status().isBadRequest());
    }

    @Test
    void overviewCountsOpenExposures() throws Exception {
        String id = createService("overview");
        upload(id, "pom.xml", utf8(pom("2.14.1")));
        mvc.perform(get("/api/overview").header("X-Api-Key", VIEWER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openBySeverity.CRITICAL").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.services").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)));
    }

    @Test
    void deletingAServiceRemovesItsExposures() throws Exception {
        String id = createService("retire");
        upload(id, "pom.xml", utf8(pom("2.14.1")));
        mvc.perform(delete("/api/services/" + id).header("X-Api-Key", WRITER)).andExpect(status().isNoContent());
        mvc.perform(get("/api/services/" + id).header("X-Api-Key", VIEWER)).andExpect(status().isNotFound());
        mvc.perform(get("/api/services/" + id + "/exposures").header("X-Api-Key", VIEWER)).andExpect(status().isNotFound());
    }

    @Test
    void sessionReportsWhatTheKeyMayDo() throws Exception {
        mvc.perform(get("/api/session").header("X-Api-Key", VIEWER))
                .andExpect(jsonPath("$.viewer").value(true))
                .andExpect(jsonPath("$.writer").value(false));
        mvc.perform(get("/api/session").header("X-Api-Key", WRITER))
                .andExpect(jsonPath("$.writer").value(true));
        mvc.perform(get("/api/session")).andExpect(status().isUnauthorized());
    }

    @Test
    void malformedIdsAreRejectedBeforeAnyLookup() throws Exception {
        mvc.perform(get("/api/services/..%2F..%2Fetc").header("X-Api-Key", VIEWER)).andExpect(status().isBadRequest());
    }

    @Test
    void liveFeedOpensForViewersAndSendsNoStoreHeaders() throws Exception {
        mvc.perform(get("/api/events").header("X-Api-Key", VIEWER))
                .andExpect(status().isOk())
                .andExpect(request().asyncStarted())
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")));
        mvc.perform(get("/api/events")).andExpect(status().isUnauthorized());
    }

    @Test
    void exposureListFiltersBySeverity() throws Exception {
        String id = createService("filter");
        upload(id, "pom.xml", utf8(pom("2.14.1")));
        mvc.perform(get("/api/exposures?severity=LOW").header("X-Api-Key", VIEWER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].severity", org.hamcrest.Matchers.everyItem(org.hamcrest.Matchers.equalTo("LOW"))));
        mvc.perform(get("/api/exposures?size=500").header("X-Api-Key", VIEWER)).andExpect(status().isBadRequest());
    }
}
