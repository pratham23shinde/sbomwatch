package dev.sbomwatch.advisory.model;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AffectedRangesTest {

    private static final List<VersionRange> LOG4J = List.of(
            new VersionRange("2.0-beta9", "2.3.1"),
            new VersionRange("2.4", "2.12.2"),
            new VersionRange("2.13.0", "2.15.0"));

    @Test
    void versionInsideARangeIsAffectedAndNamesTheFix() {
        var hit = AffectedRanges.hit(LOG4J, "2.14.1");
        assertThat(hit).isPresent();
        assertThat(hit.get().fixedVersion()).isEqualTo("2.15.0");
    }

    @Test
    void theFixedVersionItselfIsNotAffected() {
        assertThat(AffectedRanges.hit(LOG4J, "2.15.0")).isEmpty();
    }

    @Test
    void theGapBetweenBranchesIsNotAffected() {
        assertThat(AffectedRanges.hit(LOG4J, "2.12.2")).isEmpty();
    }

    @Test
    void aRangeWithoutAFixStillMatchesButHasNoFix() {
        var hit = AffectedRanges.hit(List.of(new VersionRange("1.0", null)), "1.5");
        assertThat(hit).isPresent();
        assertThat(hit.get().fixedVersion()).isNull();
    }

    @Test
    void lowestFixAcrossCoveringRangesIsChosen() {
        var ranges = List.of(new VersionRange("1.0", "3.0"), new VersionRange("1.0", "2.0"));
        assertThat(AffectedRanges.hit(ranges, "1.5").orElseThrow().fixedVersion()).isEqualTo("2.0");
    }
}
