package dev.sbomwatch.advisory.model;

/** A package version that an advisory covers. {@code fixedVersion} is the lowest release that fixes it, or null. */
public record Match(
        String ecosystem,
        String packageName,
        String version,
        String advisoryId,
        Severity severity,
        String fixedVersion,
        String summary,
        String referenceUrl) {
}
