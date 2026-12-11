package dev.sbomwatch.inventory.admin;

import dev.sbomwatch.common.web.ApiException;
import dev.sbomwatch.inventory.domain.ServiceEntity;
import dev.sbomwatch.inventory.domain.Tier;
import dev.sbomwatch.inventory.repo.ComponentRepository;
import dev.sbomwatch.inventory.repo.ExposureRepository;
import dev.sbomwatch.inventory.repo.ServiceRepository;
import dev.sbomwatch.inventory.repo.SnapshotRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.UUID;

/** Creating and removing services. Removing one deletes its snapshots and exposures with it. */
@Service
public class ServiceAdmin {

    private final ServiceRepository services;
    private final SnapshotRepository snapshots;
    private final ComponentRepository components;
    private final ExposureRepository exposures;
    private final Clock clock;

    public ServiceAdmin(ServiceRepository services, SnapshotRepository snapshots, ComponentRepository components,
                        ExposureRepository exposures, Clock clock) {
        this.services = services;
        this.snapshots = snapshots;
        this.components = components;
        this.exposures = exposures;
        this.clock = clock;
    }

    @Transactional
    public String create(String name, String owner, Tier tier) {
        if (services.existsByName(name)) {
            throw new ApiException(HttpStatus.CONFLICT, "A service with that name already exists");
        }
        String id = UUID.randomUUID().toString();
        services.save(new ServiceEntity(id, name, owner.trim(), tier, clock.instant()));
        return id;
    }

    @Transactional
    public void delete(String id) {
        ServiceEntity service = services.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "No service with that id"));
        service.setActiveSnapshotId(null);
        services.flush();
        exposures.deleteByServiceId(id);
        components.deleteByServiceId(id);
        snapshots.deleteByServiceId(id);
        services.delete(service);
    }
}
