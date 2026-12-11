package dev.sbomwatch.advisory.model;

import dev.sbomwatch.advisory.version.VersionComparator;

import java.util.List;
import java.util.Optional;

/** Decides whether a version falls inside an advisory's ranges. */
public final class AffectedRanges {

    private AffectedRanges() {
    }

    /** The lowest fixed release above {@code version} across the ranges that cover it, if any names one. */
    public static Optional<AffectedHit> hit(List<VersionRange> ranges, String version) {
        boolean covered = false;
        String lowestFix = null;
        for (VersionRange range : ranges) {
            if (!contains(range, version)) {
                continue;
            }
            covered = true;
            if (range.fixed() != null && (lowestFix == null || VersionComparator.compare(range.fixed(), lowestFix) < 0)) {
                lowestFix = range.fixed();
            }
        }
        return covered ? Optional.of(new AffectedHit(lowestFix)) : Optional.empty();
    }

    static boolean contains(VersionRange range, String version) {
        if (VersionComparator.compare(version, range.introduced()) < 0) {
            return false;
        }
        return range.fixed() == null || VersionComparator.compare(version, range.fixed()) < 0;
    }

    public record AffectedHit(String fixedVersion) {
    }
}
