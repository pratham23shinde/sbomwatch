package dev.sbomwatch.common.web;

import java.util.List;

/** One page of results. {@code total} is the size of the whole result, not of the page. */
public record Page<T>(List<T> items, int total, int page, int size) {

    public Page {
        items = List.copyOf(items);
    }
}
