package dev.sbomwatch.inventory.domain;

/** Most urgent first; sorting by ordinal puts critical at the top. */
public enum Severity {
    CRITICAL,
    HIGH,
    MEDIUM,
    LOW
}
