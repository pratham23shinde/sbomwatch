package dev.sbomwatch.inventory.ingest;

import dev.sbomwatch.common.web.ApiException;
import dev.sbomwatch.inventory.client.AdvisoryClient;
import dev.sbomwatch.inventory.domain.ComponentEntity;
import dev.sbomwatch.inventory.domain.ExposureEntity;
import dev.sbomwatch.inventory.domain.ServiceEntity;
import dev.sbomwatch.inventory.domain.SnapshotEntity;
import dev.sbomwatch.inventory.domain.SnapshotFormat;
import dev.sbomwatch.inventory.events.LiveEvents;
import dev.sbomwatch.inventory.exposure.ExposureReconciler;
import dev.sbomwatch.inventory.parse.ParseResult;
import dev.sbomwatch.inventory.parse.ParsedComponent;
import dev.sbomwatch.inventory.parse.SbomParser;
import dev.sbomwatch.inventory.domain.ExposureStatus;
import dev.sbomwatch.inventory.repo.ComponentRepository;
import dev.sbomwatch.inventory.repo.ExposureRepository;
import dev.sbomwatch.inventory.repo.ServiceRepository;
import dev.sbomwatch.inventory.repo.SnapshotRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Turns an uploaded SBOM into a snapshot. Parsing and the advisory lookup run outside the
 * database transaction, so a slow or unreachable advisory service never holds a lock. The write
 * is one transaction: a snapshot is either stored completely with its exposures or not at all.
 */
@Service
public class SnapshotService {

    /** How many individual exposure events one upload may publish; the rest are summarised. */
    static final int MAX_EVENTS_PER_UPLOAD = 25;

    private final ServiceRepository services;
    private final SnapshotRepository snapshots;
    private final ComponentRepository components;
    private final ExposureRepository exposures;
    private final AdvisoryClient advisories;
    private final ExposureReconciler reconciler;
    private final LiveEvents events;
    private final Clock clock;
    private final long maxBytes;
    private final int maxComponents;
    private final TransactionTemplate transactions;

    public SnapshotService(ServiceRepository services, SnapshotRepository snapshots, ComponentRepository components,
                           ExposureRepository exposures, AdvisoryClient advisories, ExposureReconciler reconciler, LiveEvents events, Clock clock,
                           PlatformTransactionManager transactionManager,
                           @Value("${sbomwatch.limits.max-upload-bytes}") long maxBytes,
                           @Value("${sbomwatch.limits.max-components}") int maxComponents) {
        this.transactions = new TransactionTemplate(transactionManager);
        this.services = services;
        this.snapshots = snapshots;
        this.components = components;
        this.exposures = exposures;
        this.advisories = advisories;
        this.reconciler = reconciler;
        this.events = events;
        this.clock = clock;
        this.maxBytes = maxBytes;
        this.maxComponents = maxComponents;
    }

    public record Result(String snapshotId, SnapshotFormat format, int componentCount, int skipped,
                         int exposuresOpened, int openExposures) {
    }

    public Result ingest(String serviceId, String sourceName, byte[] bytes) {
        if (!services.existsById(serviceId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "No service with that id");
        }
        if (bytes.length > maxBytes) {
            throw new ApiException(HttpStatus.PAYLOAD_TOO_LARGE, "The upload is larger than the limit");
        }
        ParseResult parsed = SbomParser.parse(bytes, maxComponents);
        if (parsed.components().isEmpty()) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "No pinned package versions were found in this file");
        }
        List<AdvisoryClient.Advisory> matches = advisories.match(parsed.components());
        // Called through the template, not through this class, so the write really runs in a transaction.
        return transactions.execute(status -> store(serviceId, sourceName, parsed, matches));
    }

    Result store(String serviceId, String sourceName, ParseResult parsed, List<AdvisoryClient.Advisory> matches) {
        ServiceEntity service = services.findById(serviceId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "No service with that id"));
        Instant now = clock.instant();
        String snapshotId = UUID.randomUUID().toString();

        snapshots.save(new SnapshotEntity(snapshotId, serviceId, sourceName, parsed.format(),
                parsed.components().size(), parsed.skipped(), now));
        List<ComponentEntity> rows = new ArrayList<>(parsed.components().size());
        for (ParsedComponent c : parsed.components()) {
            rows.add(new ComponentEntity(UUID.randomUUID().toString(), snapshotId, c.ecosystem(), c.name(),
                    c.version(), c.purl()));
        }
        components.saveAll(rows);
        service.setActiveSnapshotId(snapshotId);

        List<ExposureEntity> opened = reconciler.reconcile(serviceId, matches, now);
        // Every open exposure the service has now, not only the ones this upload opened.
        int openNow = (int) exposures.findByServiceId(serviceId).stream()
                .filter(e -> e.getStatus() == ExposureStatus.OPEN).count();
        events.publish("snapshot.ingested", Map.of(
                "serviceId", serviceId,
                "serviceName", service.getName(),
                "format", parsed.format().name(),
                "componentCount", parsed.components().size(),
                "exposuresOpened", opened.size()));
        for (ExposureEntity e : opened.subList(0, Math.min(MAX_EVENTS_PER_UPLOAD, opened.size()))) {
            events.publish("exposure.opened", Map.of(
                    "exposureId", e.getId(),
                    "serviceId", serviceId,
                    "serviceName", service.getName(),
                    "advisoryId", e.getAdvisoryId(),
                    "severity", e.getSeverity().name(),
                    "packageName", e.getPackageName(),
                    "version", e.getVersion()));
        }
        return new Result(snapshotId, parsed.format(), parsed.components().size(), parsed.skipped(),
                opened.size(), openNow);
    }
}
