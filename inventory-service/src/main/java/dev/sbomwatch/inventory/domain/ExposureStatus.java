package dev.sbomwatch.inventory.domain;

/**
 * OPEN: the service ships a vulnerable version and nobody has decided what to do.
 * ACKNOWLEDGED: a person has accepted the risk for now, with a reason on record.
 * RESOLVED: the service no longer ships the vulnerable version.
 */
public enum ExposureStatus {
    OPEN,
    ACKNOWLEDGED,
    RESOLVED
}
