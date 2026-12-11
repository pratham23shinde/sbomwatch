package dev.sbomwatch.advisory.web;

import dev.sbomwatch.advisory.catalogue.AdvisoryCatalogue;
import dev.sbomwatch.advisory.client.InventoryNotifier;
import dev.sbomwatch.advisory.model.Advisory;
import dev.sbomwatch.advisory.model.Ecosystem;
import dev.sbomwatch.advisory.model.Severity;
import dev.sbomwatch.common.web.ApiException;
import dev.sbomwatch.common.web.Page;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Validated
@RestController
@RequestMapping("/api/advisories")
public class AdvisoryController {

    private final AdvisoryCatalogue catalogue;
    private final InventoryNotifier notifier;

    public AdvisoryController(AdvisoryCatalogue catalogue, InventoryNotifier notifier) {
        this.catalogue = catalogue;
        this.notifier = notifier;
    }

    @GetMapping
    public Page<Advisory> list(
            @RequestParam(required = false) Ecosystem ecosystem,
            @RequestParam(name = "package", required = false) @Size(max = 214) String packageName,
            @RequestParam(required = false) Severity severity,
            @RequestParam(name = "q", required = false) @Size(max = 120) String text,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "50") @Min(1) @Max(100) int size) {
        List<Advisory> all = catalogue.search(ecosystem, packageName, severity, text);
        int from = Math.min(page * size, all.size());
        int to = Math.min(from + size, all.size());
        return new Page<>(all.subList(from, to), all.size(), page, size);
    }

    @GetMapping("/{id}")
    public Advisory get(@PathVariable @Pattern(regexp = "^CVE-\\d{4}-\\d{4,7}$") String id) {
        return catalogue.find(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "No advisory with that id"));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Advisory create(@Valid @RequestBody Advisory advisory) {
        catalogue.add(advisory);
        // The inventory re-checks its services for this package. A failed call is logged, not returned:
        // the advisory is stored either way, and a later change to the package will check again.
        notifier.packageChanged(advisory.ecosystem(), advisory.packageName());
        return advisory;
    }
}
