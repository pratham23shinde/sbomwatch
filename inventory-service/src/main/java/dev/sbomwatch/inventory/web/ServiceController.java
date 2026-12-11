package dev.sbomwatch.inventory.web;

import dev.sbomwatch.common.web.Page;
import dev.sbomwatch.inventory.admin.ServiceAdmin;
import dev.sbomwatch.inventory.domain.ExposureStatus;
import dev.sbomwatch.inventory.domain.Severity;
import dev.sbomwatch.inventory.ingest.SnapshotService;
import dev.sbomwatch.inventory.query.InventoryQueries;
import dev.sbomwatch.inventory.query.Views.ComponentView;
import dev.sbomwatch.inventory.query.Views.ExposureView;
import dev.sbomwatch.inventory.query.Views.ServiceSummary;
import dev.sbomwatch.inventory.query.Views.SnapshotView;
import dev.sbomwatch.common.web.ApiException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

@Validated
@RestController
@RequestMapping("/api/services")
public class ServiceController {

    public record SnapshotResponse(String snapshotId, String format, int componentCount, int skipped,
                                   int exposuresOpened, int openExposures) {
    }

    private final InventoryQueries queries;
    private final ServiceAdmin admin;
    private final SnapshotService snapshots;

    public ServiceController(InventoryQueries queries, ServiceAdmin admin, SnapshotService snapshots) {
        this.queries = queries;
        this.admin = admin;
        this.snapshots = snapshots;
    }

    @GetMapping
    public List<ServiceSummary> list() {
        return queries.services();
    }

    @PostMapping
    public ResponseEntity<ServiceSummary> create(@Valid @RequestBody Requests.CreateService body) {
        String id = admin.create(body.name(), body.owner(), body.tier());
        return ResponseEntity.status(HttpStatus.CREATED).body(find(id));
    }

    @GetMapping("/{id}")
    public ServiceSummary get(@PathVariable @Pattern(regexp = Requests.ID) String id) {
        return find(id);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable @Pattern(regexp = Requests.ID) String id) {
        admin.delete(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/components")
    public Page<ComponentView> components(
            @PathVariable @Pattern(regexp = Requests.ID) String id,
            @RequestParam(name = "q", required = false) @Size(max = 120) String query,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "50") @Min(1) @Max(100) int size) {
        find(id);
        return queries.components(id, query, page, size);
    }

    @GetMapping("/{id}/snapshots")
    public List<SnapshotView> snapshots(@PathVariable @Pattern(regexp = Requests.ID) String id) {
        find(id);
        return queries.snapshots(id);
    }

    @PostMapping(value = "/{id}/snapshots", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<SnapshotResponse> upload(@PathVariable @Pattern(regexp = Requests.ID) String id,
                                                   @RequestParam("file") MultipartFile file) throws IOException {
        if (file.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Choose a file to upload");
        }
        SnapshotService.Result result = snapshots.ingest(id, sourceName(file.getOriginalFilename()), file.getBytes());
        return ResponseEntity.status(HttpStatus.CREATED).body(new SnapshotResponse(result.snapshotId(),
                result.format().label(), result.componentCount(), result.skipped(), result.exposuresOpened(),
                result.openExposures()));
    }

    @GetMapping("/{id}/exposures")
    public Page<ExposureView> exposures(
            @PathVariable @Pattern(regexp = Requests.ID) String id,
            @RequestParam(required = false) ExposureStatus status,
            @RequestParam(required = false) Severity severity,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "50") @Min(1) @Max(100) int size) {
        find(id);
        return queries.exposures(id, status, severity, page, size);
    }

    private ServiceSummary find(String id) {
        return queries.service(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "No service with that id"));
    }

    /** The name the caller gave the file, cleaned so it cannot carry a path or control characters. */
    static String sourceName(String original) {
        if (original == null || original.isBlank()) {
            return "upload";
        }
        String cleaned = original.replaceAll("[\\\\/]", "_").replaceAll("\\p{Cntrl}", "").trim();
        if (cleaned.isEmpty()) {
            return "upload";
        }
        return cleaned.length() > 120 ? cleaned.substring(0, 120) : cleaned;
    }
}
