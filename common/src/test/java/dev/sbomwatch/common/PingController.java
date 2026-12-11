package dev.sbomwatch.common;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** A tiny surface to exercise the shared security rules end to end. */
@RestController
class PingController {

    record Body(@NotBlank String name) {
    }

    @GetMapping("/api/ping")
    String get() {
        return "pong";
    }

    @PostMapping("/api/ping")
    String post(@Valid @RequestBody Body body) {
        return body.name();
    }

    @GetMapping("/internal/ping")
    String internal() {
        return "internal";
    }
}
