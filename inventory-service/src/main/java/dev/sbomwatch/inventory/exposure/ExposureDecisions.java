package dev.sbomwatch.inventory.exposure;

import dev.sbomwatch.common.web.ApiException;
import dev.sbomwatch.inventory.domain.ExposureEntity;
import dev.sbomwatch.inventory.domain.ExposureStatus;
import dev.sbomwatch.inventory.events.LiveEvents;
import dev.sbomwatch.inventory.repo.ExposureRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.Map;

/** A person accepting or revisiting a risk. Every decision keeps who made it, when, and why. */
@Service
public class ExposureDecisions {

    private final ExposureRepository exposures;
    private final LiveEvents events;
    private final Clock clock;

    public ExposureDecisions(ExposureRepository exposures, LiveEvents events, Clock clock) {
        this.exposures = exposures;
        this.events = events;
        this.clock = clock;
    }

    @Transactional
    public ExposureEntity acknowledge(String exposureId, String by, String reason) {
        ExposureEntity exposure = find(exposureId);
        if (exposure.getStatus() != ExposureStatus.OPEN) {
            throw new ApiException(HttpStatus.CONFLICT, "Only an open exposure can be acknowledged");
        }
        exposure.acknowledge(by.trim(), reason.trim(), clock.instant());
        publish(exposure);
        return exposure;
    }

    @Transactional
    public ExposureEntity undoAcknowledgement(String exposureId) {
        ExposureEntity exposure = find(exposureId);
        if (exposure.getStatus() != ExposureStatus.ACKNOWLEDGED) {
            throw new ApiException(HttpStatus.CONFLICT, "Only an acknowledged exposure can be reopened");
        }
        exposure.undoAcknowledgement(clock.instant());
        publish(exposure);
        return exposure;
    }

    private ExposureEntity find(String id) {
        return exposures.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "No exposure with that id"));
    }

    private void publish(ExposureEntity exposure) {
        events.publish("exposure.updated", Map.of(
                "exposureId", exposure.getId(),
                "serviceId", exposure.getServiceId(),
                "status", exposure.getStatus().name()));
    }
}
