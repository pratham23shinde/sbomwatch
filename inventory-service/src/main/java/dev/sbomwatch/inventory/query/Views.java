package dev.sbomwatch.inventory.query;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/** The shapes the API returns. Nothing here exposes an entity or an internal id beyond the public ones. */
public final class Views {

    private Views() {
    }

    public record ServiceSummary(String id, String name, String owner, String tier, Instant createdAt,
                                 int componentCount, Map<String, Long> openBySeverity, long acknowledged,
                                 Instant lastIngestAt) {
    }

    public record SnapshotView(String id, String source, String format, int componentCount, int skipped,
                               Instant ingestedAt, boolean active) {
    }

    public record ComponentView(String ecosystem, String name, String version, String purl) {
    }

    public record ExposureView(String id, String serviceId, String serviceName, String ecosystem, String packageName,
                               String version, String advisoryId, String severity, String fixedVersion, String summary,
                               String referenceUrl, String status, Instant detectedAt, Instant resolvedAt,
                               String decidedBy, String decisionNote, Instant decidedAt) {
    }

    public record TopPackage(String ecosystem, String packageName, long services, long exposures) {
    }

    public record Overview(long services, long components, Map<String, Long> openBySeverity, long acknowledged,
                           long servicesAffected, Instant lastIngestAt, List<TopPackage> topPackages) {
    }
}
