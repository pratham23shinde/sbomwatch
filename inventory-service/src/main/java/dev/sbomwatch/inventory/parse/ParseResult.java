package dev.sbomwatch.inventory.parse;

import dev.sbomwatch.inventory.domain.SnapshotFormat;

import java.util.List;

/** Components found, plus a count of entries that were skipped and why (unpinned, local, test scope, invalid). */
public record ParseResult(SnapshotFormat format, List<ParsedComponent> components, int skipped) {

    public ParseResult {
        components = List.copyOf(components);
    }
}
