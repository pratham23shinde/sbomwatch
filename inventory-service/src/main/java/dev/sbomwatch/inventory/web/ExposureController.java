package dev.sbomwatch.inventory.web;

import dev.sbomwatch.common.web.ApiException;
import dev.sbomwatch.common.web.Page;
import dev.sbomwatch.inventory.domain.ExposureStatus;
import dev.sbomwatch.inventory.domain.Severity;
import dev.sbomwatch.inventory.exposure.ExposureDecisions;
import dev.sbomwatch.inventory.query.InventoryQueries;
import dev.sbomwatch.inventory.query.Views.ExposureView;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/exposures")
public class ExposureController {

    private final InventoryQueries queries;
    private final ExposureDecisions decisions;

    public ExposureController(InventoryQueries queries, ExposureDecisions decisions) {
        this.queries = queries;
        this.decisions = decisions;
    }

    @GetMapping
    public Page<ExposureView> list(
            @RequestParam(required = false) ExposureStatus status,
            @RequestParam(required = false) Severity severity,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "50") @Min(1) @Max(100) int size) {
        return queries.exposures(null, status, severity, page, size);
    }

    @PostMapping("/{id}/acknowledge")
    public ExposureView acknowledge(@PathVariable @Pattern(regexp = Requests.ID) String id,
                                    @Valid @RequestBody Requests.Acknowledge body) {
        decisions.acknowledge(id, body.by(), body.reason());
        return view(id);
    }

    @PostMapping("/{id}/reopen")
    public ExposureView reopen(@PathVariable @Pattern(regexp = Requests.ID) String id,
                               @Valid @RequestBody Requests.Reopen body) {
        decisions.undoAcknowledgement(id);
        return view(id);
    }

    private ExposureView view(String id) {
        return queries.exposure(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "No exposure with that id"));
    }
}
