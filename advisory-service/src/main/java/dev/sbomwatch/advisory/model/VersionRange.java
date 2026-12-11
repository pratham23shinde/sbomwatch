package dev.sbomwatch.advisory.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * One span of affected versions: from {@code introduced} (inclusive) up to {@code fixed}
 * (exclusive). A null {@code fixed} means no release fixes the issue yet.
 */
public record VersionRange(
        @NotBlank @Pattern(regexp = VersionPattern.REGEX) String introduced,
        @Pattern(regexp = VersionPattern.REGEX) String fixed) {
}
