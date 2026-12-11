package dev.sbomwatch.inventory.exposure;

import dev.sbomwatch.inventory.client.AdvisoryClient;
import dev.sbomwatch.inventory.domain.Ecosystem;
import dev.sbomwatch.inventory.domain.ExposureEntity;
import dev.sbomwatch.inventory.domain.ExposureStatus;
import dev.sbomwatch.inventory.domain.Severity;
import dev.sbomwatch.inventory.repo.ExposureRepository;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Brings a service's exposures in line with what it ships now. Matches that are new become open
 * exposures; matches that are still there keep their status and decision; exposures whose match
 * has gone are resolved, not deleted, so the history survives.
 */
@Component
public class ExposureReconciler {

    private final ExposureRepository exposures;

    public ExposureReconciler(ExposureRepository exposures) {
        this.exposures = exposures;
    }

    /** Returns the exposures that were opened or reopened by this pass. */
    public List<ExposureEntity> reconcile(String serviceId, List<AdvisoryClient.Advisory> matches, Instant now) {
        Map<String, ExposureEntity> existing = new LinkedHashMap<>();
        for (ExposureEntity e : exposures.findByServiceId(serviceId)) {
            existing.put(key(e.getEcosystem().name(), e.getPackageName(), e.getVersion(), e.getAdvisoryId()), e);
        }

        Set<String> wanted = new HashSet<>();
        List<ExposureEntity> opened = new ArrayList<>();
        for (AdvisoryClient.Advisory match : matches) {
            String key = key(match.ecosystem(), match.packageName(), match.version(), match.advisoryId());
            if (!wanted.add(key)) {
                continue;
            }
            Severity severity = Severity.valueOf(match.severity());
            ExposureEntity current = existing.get(key);
            if (current == null) {
                ExposureEntity created = new ExposureEntity(UUID.randomUUID().toString(), serviceId,
                        Ecosystem.valueOf(match.ecosystem()), match.packageName(), match.version(), match.advisoryId(),
                        severity, match.fixedVersion(), match.summary(), match.referenceUrl(), now);
                exposures.save(created);
                opened.add(created);
            } else {
                current.refreshDetails(severity, match.fixedVersion(), match.summary(), match.referenceUrl());
                if (current.getStatus() == ExposureStatus.RESOLVED) {
                    current.reopen(now);
                    opened.add(current);
                }
            }
        }

        for (Map.Entry<String, ExposureEntity> entry : existing.entrySet()) {
            ExposureEntity e = entry.getValue();
            if (!wanted.contains(entry.getKey()) && e.getStatus() != ExposureStatus.RESOLVED) {
                e.resolve(now);
            }
        }
        return opened;
    }

    static String key(String ecosystem, String packageName, String version, String advisoryId) {
        return ecosystem + "|" + packageName + "|" + version + "|" + advisoryId;
    }
}
