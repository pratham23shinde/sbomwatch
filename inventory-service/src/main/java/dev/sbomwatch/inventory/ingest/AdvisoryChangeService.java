package dev.sbomwatch.inventory.ingest;

import dev.sbomwatch.common.web.ApiException;
import dev.sbomwatch.inventory.client.AdvisoryClient;
import dev.sbomwatch.inventory.domain.ComponentEntity;
import dev.sbomwatch.inventory.domain.Ecosystem;
import dev.sbomwatch.inventory.domain.ExposureEntity;
import dev.sbomwatch.inventory.domain.ServiceEntity;
import dev.sbomwatch.inventory.events.LiveEvents;
import dev.sbomwatch.inventory.exposure.ExposureReconciler;
import dev.sbomwatch.inventory.repo.ComponentRepository;
import dev.sbomwatch.inventory.repo.ServiceRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Re-checks every service that ships a package whose advisories just changed. */
@Service
public class AdvisoryChangeService {

    private static final Logger log = LoggerFactory.getLogger(AdvisoryChangeService.class);

    public record Outcome(int servicesChecked, int servicesFailed) {
    }

    private final ServiceRepository services;
    private final ComponentRepository components;
    private final AdvisoryClient advisories;
    private final ExposureReconciler reconciler;
    private final LiveEvents events;
    private final Clock clock;
    private final TransactionTemplate transactions;

    public AdvisoryChangeService(ServiceRepository services, ComponentRepository components, AdvisoryClient advisories,
                                 ExposureReconciler reconciler, LiveEvents events, Clock clock,
                                 PlatformTransactionManager transactionManager) {
        this.transactions = new TransactionTemplate(transactionManager);
        this.services = services;
        this.components = components;
        this.advisories = advisories;
        this.reconciler = reconciler;
        this.events = events;
        this.clock = clock;
    }

    public Outcome packageChanged(Ecosystem ecosystem, String packageName) {
        List<String> ids = services.findIdsShipping(ecosystem, ecosystem.normalizeName(packageName));
        int failed = 0;
        for (String id : ids) {
            try {
                recheck(id);
            } catch (ApiException e) {
                failed++;
                log.warn("Could not re-check service {} after an advisory change: {}", id, e.getMessage());
            }
        }
        events.publish("advisory.changed", Map.of(
                "ecosystem", ecosystem.name(),
                "packageName", ecosystem.normalizeName(packageName),
                "servicesChecked", ids.size()));
        return new Outcome(ids.size(), failed);
    }

    /** Matching happens outside the transaction; the reconcile is one short transaction. */
    void recheck(String serviceId) {
        ServiceEntity service = services.findById(serviceId).orElse(null);
        if (service == null || service.getActiveSnapshotId() == null) {
            return;
        }
        List<AdvisoryClient.Advisory> matches = advisories.match(toParsed(service.getActiveSnapshotId()));
        transactions.executeWithoutResult(status -> apply(serviceId, matches));
    }

    private List<dev.sbomwatch.inventory.parse.ParsedComponent> toParsed(String snapshotId) {
        List<dev.sbomwatch.inventory.parse.ParsedComponent> out = new ArrayList<>();
        for (ComponentEntity c : components.findBySnapshotId(snapshotId)) {
            out.add(new dev.sbomwatch.inventory.parse.ParsedComponent(c.getEcosystem(), c.getName(), c.getVersion(), c.getPurl()));
        }
        return out;
    }

    void apply(String serviceId, List<AdvisoryClient.Advisory> matches) {
        ServiceEntity service = services.findById(serviceId).orElse(null);
        if (service == null) {
            return;
        }
        List<ExposureEntity> opened = reconciler.reconcile(serviceId, matches, clock.instant());
        for (ExposureEntity e : opened) {
            events.publish("exposure.opened", Map.of(
                    "exposureId", e.getId(),
                    "serviceId", serviceId,
                    "serviceName", service.getName(),
                    "advisoryId", e.getAdvisoryId(),
                    "severity", e.getSeverity().name(),
                    "packageName", e.getPackageName(),
                    "version", e.getVersion()));
        }
    }
}
