package dev.sbomwatch.inventory.web;

import dev.sbomwatch.inventory.domain.Ecosystem;
import dev.sbomwatch.inventory.domain.Tier;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Request bodies. Names are checked against a whitelist of characters, not a blacklist. */
final class Requests {

    static final String PERSON = "^[\\p{L}\\p{N} .'-]{1,60}$";
    static final String SERVICE_NAME = "^[a-z0-9][a-z0-9-]{1,58}[a-z0-9]$";
    static final String OWNER = "^[\\p{L}\\p{N} .,'&()/_-]{1,80}$";
    static final String ID = "^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$";
    static final String ADVISORY = "^CVE-\\d{4}-\\d{4,7}$";

    private Requests() {
    }

    record CreateService(
            @NotBlank @Pattern(regexp = SERVICE_NAME, message = "use 3 to 60 lowercase letters, digits or hyphens") String name,
            @NotBlank @Pattern(regexp = OWNER) String owner,
            @NotNull Tier tier) {
    }

    record Acknowledge(
            @NotBlank @Pattern(regexp = PERSON) String by,
            @NotBlank @Size(min = 10, max = 280) String reason) {
    }

    record Reopen(@NotBlank @Pattern(regexp = PERSON) String by) {
    }

    record AdvisoryChanged(
            @NotNull Ecosystem ecosystem,
            @NotBlank @Size(max = 214) String packageName) {
    }
}
