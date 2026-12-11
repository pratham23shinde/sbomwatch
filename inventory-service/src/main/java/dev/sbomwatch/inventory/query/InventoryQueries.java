package dev.sbomwatch.inventory.query;

import dev.sbomwatch.common.web.Page;
import dev.sbomwatch.inventory.domain.ComponentEntity;
import dev.sbomwatch.inventory.domain.ExposureEntity;
import dev.sbomwatch.inventory.domain.ExposureStatus;
import dev.sbomwatch.inventory.domain.ServiceEntity;
import dev.sbomwatch.inventory.domain.Severity;
import dev.sbomwatch.inventory.domain.SnapshotEntity;
import dev.sbomwatch.inventory.query.Views.ComponentView;
import dev.sbomwatch.inventory.query.Views.ExposureView;
import dev.sbomwatch.inventory.query.Views.Overview;
import dev.sbomwatch.inventory.query.Views.ServiceSummary;
import dev.sbomwatch.inventory.query.Views.SnapshotView;
import dev.sbomwatch.inventory.query.Views.TopPackage;
import dev.sbomwatch.inventory.repo.ComponentRepository;
import dev.sbomwatch.inventory.repo.ExposureRepository;
import dev.sbomwatch.inventory.repo.ServiceRepository;
import dev.sbomwatch.inventory.repo.SnapshotRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/** Read-side views for the console. Everything is computed from the stored snapshots and exposures. */
@Service
@Transactional(readOnly = true)
public class InventoryQueries {

    private final ServiceRepository services;
    private final SnapshotRepository snapshots;
    private final ComponentRepository components;
    private final ExposureRepository exposures;

    public InventoryQueries(ServiceRepository services, SnapshotRepository snapshots,
                            ComponentRepository components, ExposureRepository exposures) {
        this.services = services;
        this.snapshots = snapshots;
        this.components = components;
        this.exposures = exposures;
    }

    public List<ServiceSummary> services() {
        Map<String, List<ExposureEntity>> open = openExposuresByService();
        List<ServiceSummary> out = new ArrayList<>();
        for (ServiceEntity s : services.findAllByOrderByNameAsc()) {
            SnapshotEntity latest = latestSnapshot(s.getId());
            long acknowledged = exposures.findByServiceId(s.getId()).stream()
                    .filter(e -> e.getStatus() == ExposureStatus.ACKNOWLEDGED).count();
            out.add(new ServiceSummary(s.getId(), s.getName(), s.getOwner(), s.getTier().name(), s.getCreatedAt(),
                    latest == null ? 0 : latest.getComponentCount(),
                    countBySeverity(open.getOrDefault(s.getId(), List.of())),
                    acknowledged,
                    latest == null ? null : latest.getIngestedAt()));
        }
        return out;
    }

    public Optional<ServiceSummary> service(String id) {
        return services().stream().filter(s -> s.id().equals(id)).findFirst();
    }

    public Page<ComponentView> components(String serviceId, String query, int page, int size) {
        String snapshotId = activeSnapshotId(serviceId);
        if (snapshotId == null) {
            return new Page<>(List.of(), 0, page, size);
        }
        var result = components.search(snapshotId, query == null ? "" : query.trim(),
                PageRequest.of(page, size, org.springframework.data.domain.Sort.by("name", "version")));
        return new Page<>(result.getContent().stream().map(InventoryQueries::component).toList(),
                (int) result.getTotalElements(), page, size);
    }

    public List<SnapshotView> snapshots(String serviceId) {
        String active = activeSnapshotId(serviceId);
        return snapshots.findByServiceIdOrderByIngestedAtDesc(serviceId).stream()
                .map(s -> new SnapshotView(s.getId(), s.getSourceName(), s.getFormat().label(),
                        s.getComponentCount(), s.getSkippedCount(), s.getIngestedAt(), s.getId().equals(active)))
                .toList();
    }

    public Page<ExposureView> exposures(String serviceId, ExposureStatus status, Severity severity, int page, int size) {
        var names = serviceNames();
        var result = serviceId == null
                ? exposures.searchAll(status, severity, PageRequest.of(page, size,
                org.springframework.data.domain.Sort.by("severity", "packageName")))
                : exposures.search(serviceId, status, severity, PageRequest.of(page, size,
                org.springframework.data.domain.Sort.by("severity", "packageName")));
        return new Page<>(result.getContent().stream().map(e -> exposure(e, names)).toList(),
                (int) result.getTotalElements(), page, size);
    }

    public List<ExposureView> blastRadius(String advisoryId) {
        var names = serviceNames();
        return exposures.findByAdvisoryIdOrderByServiceIdAsc(advisoryId).stream()
                .map(e -> exposure(e, names))
                .sorted((a, b) -> a.serviceName().compareToIgnoreCase(b.serviceName()))
                .toList();
    }

    public Optional<ExposureView> exposure(String id) {
        var names = serviceNames();
        return exposures.findById(id).map(e -> exposure(e, names));
    }

    public Overview overview() {
        List<ExposureEntity> live = exposures.findByStatusNot(ExposureStatus.RESOLVED);
        Map<String, Long> open = new HashMap<>();
        for (ExposureEntity e : live) {
            if (e.getStatus() == ExposureStatus.OPEN) {
                open.merge(e.getSeverity().name(), 1L, Long::sum);
            }
        }
        Map<String, Long> bySeverity = new java.util.LinkedHashMap<>();
        for (Severity severity : Severity.values()) {
            bySeverity.put(severity.name(), open.getOrDefault(severity.name(), 0L));
        }
        long acknowledged = live.stream().filter(e -> e.getStatus() == ExposureStatus.ACKNOWLEDGED).count();
        Set<String> affected = new HashSet<>();
        Map<String, Map<String, Object>> packages = new HashMap<>();
        for (ExposureEntity e : live) {
            if (e.getStatus() != ExposureStatus.OPEN) continue;
            affected.add(e.getServiceId());
            String key = e.getEcosystem().name() + "|" + e.getPackageName();
            Map<String, Object> row = packages.computeIfAbsent(key, k -> new HashMap<>(Map.of(
                    "ecosystem", e.getEcosystem().name(), "name", e.getPackageName(),
                    "services", new HashSet<String>(), "exposures", 0L)));
            @SuppressWarnings("unchecked")
            Set<String> svc = (Set<String>) row.get("services");
            svc.add(e.getServiceId());
            row.put("exposures", (Long) row.get("exposures") + 1);
        }
        List<TopPackage> top = packages.values().stream()
                .map(row -> new TopPackage((String) row.get("ecosystem"), (String) row.get("name"),
                        ((Set<?>) row.get("services")).size(), (Long) row.get("exposures")))
                .sorted((a, b) -> Long.compare(b.exposures(), a.exposures()))
                .limit(5)
                .toList();
        return new Overview(services.count(), services.countActiveComponents(), bySeverity, acknowledged,
                affected.size(), snapshots.latestIngestAt(), top);
    }

    private String activeSnapshotId(String serviceId) {
        return services.findById(serviceId).map(ServiceEntity::getActiveSnapshotId).orElse(null);
    }

    private SnapshotEntity latestSnapshot(String serviceId) {
        List<SnapshotEntity> all = snapshots.findByServiceIdOrderByIngestedAtDesc(serviceId);
        return all.isEmpty() ? null : all.get(0);
    }

    private Map<String, List<ExposureEntity>> openExposuresByService() {
        return exposures.findByStatusNot(ExposureStatus.RESOLVED).stream()
                .filter(e -> e.getStatus() == ExposureStatus.OPEN)
                .collect(Collectors.groupingBy(ExposureEntity::getServiceId));
    }

    private static Map<String, Long> countBySeverity(List<ExposureEntity> list) {
        EnumMap<Severity, Long> counts = new EnumMap<>(Severity.class);
        for (Severity s : Severity.values()) counts.put(s, 0L);
        list.forEach(e -> counts.merge(e.getSeverity(), 1L, Long::sum));
        Map<String, Long> out = new java.util.LinkedHashMap<>();
        counts.forEach((k, v) -> out.put(k.name(), v));
        return out;
    }

    private Map<String, String> serviceNames() {
        return services.findAll().stream().collect(Collectors.toMap(ServiceEntity::getId, ServiceEntity::getName));
    }

    private static ComponentView component(ComponentEntity c) {
        return new ComponentView(c.getEcosystem().name(), c.getName(), c.getVersion(), c.getPurl());
    }

    private static ExposureView exposure(ExposureEntity e, Map<String, String> names) {
        return new ExposureView(e.getId(), e.getServiceId(), Objects.requireNonNullElse(names.get(e.getServiceId()), "unknown"),
                e.getEcosystem().name(), e.getPackageName(), e.getVersion(), e.getAdvisoryId(), e.getSeverity().name(),
                e.getFixedVersion(), e.getSummary(), e.getReferenceUrl(), e.getStatus().name(), e.getDetectedAt(),
                e.getResolvedAt(), e.getDecidedBy(), e.getDecisionNote(), e.getDecidedAt());
    }
}
