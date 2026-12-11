package dev.sbomwatch.inventory.web;

import dev.sbomwatch.inventory.query.InventoryQueries;
import dev.sbomwatch.inventory.query.Views.Overview;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class OverviewController {

    private final InventoryQueries queries;

    public OverviewController(InventoryQueries queries) {
        this.queries = queries;
    }

    @GetMapping("/api/overview")
    public Overview overview() {
        return queries.overview();
    }
}
