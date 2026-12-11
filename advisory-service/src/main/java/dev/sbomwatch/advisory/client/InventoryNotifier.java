package dev.sbomwatch.advisory.client;

import dev.sbomwatch.advisory.model.Ecosystem;
import dev.sbomwatch.common.security.ApiKeyAuthenticationFilter;
import dev.sbomwatch.common.security.SecurityProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.Map;

/** Tells the inventory service that a package's advisories changed. Sends only the package name, never data about services. */
@Component
public class InventoryNotifier {

    private static final Logger log = LoggerFactory.getLogger(InventoryNotifier.class);

    private final RestClient client;
    private final String internalKey;

    public InventoryNotifier(RestClient inventoryClient, SecurityProperties properties) {
        this.client = inventoryClient;
        this.internalKey = properties.internalKey();
    }

    public void packageChanged(Ecosystem ecosystem, String packageName) {
        try {
            client.post()
                    .uri("/internal/advisories/changed")
                    .header(ApiKeyAuthenticationFilter.INTERNAL_KEY_HEADER, internalKey)
                    .body(Map.of("ecosystem", ecosystem.name(), "packageName", packageName))
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException e) {
            log.warn("Inventory did not accept the change for {} {}: {}", ecosystem, packageName, e.getMessage());
        }
    }
}
