package dev.sbomwatch.inventory.client;

import dev.sbomwatch.common.security.ApiKeyAuthenticationFilter;
import dev.sbomwatch.common.security.SecurityProperties;
import dev.sbomwatch.common.web.ApiException;
import dev.sbomwatch.inventory.parse.ParsedComponent;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Asks the advisory service which of these package versions are covered by an advisory. */
@Component
public class AdvisoryClient {

    /** Stays under the advisory service's limit of 5000 queries per request. */
    static final int BATCH = 1000;

    public record Advisory(String ecosystem, String packageName, String version, String advisoryId,
                           String severity, String fixedVersion, String summary, String referenceUrl) {
    }

    private record MatchResponse(List<Advisory> matches) {
    }

    private final RestClient client;
    private final String internalKey;

    public AdvisoryClient(RestClient advisoryClient, SecurityProperties properties) {
        this.client = advisoryClient;
        this.internalKey = properties.internalKey();
    }

    public List<Advisory> match(List<ParsedComponent> components) {
        List<Advisory> all = new ArrayList<>();
        for (int from = 0; from < components.size(); from += BATCH) {
            List<ParsedComponent> batch = components.subList(from, Math.min(from + BATCH, components.size()));
            List<Map<String, String>> packages = batch.stream()
                    .map(c -> Map.of("ecosystem", c.ecosystem().name(), "name", c.name(), "version", c.version()))
                    .toList();
            try {
                MatchResponse response = client.post()
                        .uri("/internal/match")
                        .header(ApiKeyAuthenticationFilter.INTERNAL_KEY_HEADER, internalKey)
                        .body(Map.of("packages", packages))
                        .retrieve()
                        .body(MatchResponse.class);
                if (response != null && response.matches() != null) {
                    all.addAll(response.matches());
                }
            } catch (RestClientException e) {
                throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
                        "The advisory service is not reachable, so nothing was stored. Try again shortly.");
            }
        }
        return all;
    }
}
