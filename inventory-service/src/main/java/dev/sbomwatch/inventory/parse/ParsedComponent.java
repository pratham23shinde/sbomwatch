package dev.sbomwatch.inventory.parse;

import dev.sbomwatch.inventory.domain.Ecosystem;

/** One package version found in an upload, already normalised and validated. */
public record ParsedComponent(Ecosystem ecosystem, String name, String version, String purl) {
}
