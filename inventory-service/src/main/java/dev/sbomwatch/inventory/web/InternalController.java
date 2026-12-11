package dev.sbomwatch.inventory.web;

import dev.sbomwatch.inventory.ingest.AdvisoryChangeService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** Internal: only the advisory service calls this, with the internal key. It carries a package name, nothing about services. */
@RestController
public class InternalController {

    private final AdvisoryChangeService changes;

    public InternalController(AdvisoryChangeService changes) {
        this.changes = changes;
    }

    @PostMapping("/internal/advisories/changed")
    public ResponseEntity<AdvisoryChangeService.Outcome> changed(@Valid @RequestBody Requests.AdvisoryChanged body) {
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(changes.packageChanged(body.ecosystem(), body.packageName()));
    }
}
