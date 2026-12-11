package dev.sbomwatch.inventory.web;

import dev.sbomwatch.inventory.query.InventoryQueries;
import dev.sbomwatch.inventory.query.Views.ExposureView;
import jakarta.validation.constraints.Pattern;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Every service that ships one advisory, which versions it has, and where each one stands. */
@Validated
@RestController
@RequestMapping("/api/blast-radius")
public class BlastRadiusController {

    private final InventoryQueries queries;

    public BlastRadiusController(InventoryQueries queries) {
        this.queries = queries;
    }

    @GetMapping("/{advisoryId}")
    public List<ExposureView> radius(@PathVariable @Pattern(regexp = Requests.ADVISORY) String advisoryId) {
        return queries.blastRadius(advisoryId);
    }
}
