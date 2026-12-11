package dev.sbomwatch.advisory.model;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

/** One vulnerability as the catalogue stores it. The reference is always an https link. */
public record Advisory(
        @NotBlank @Pattern(regexp = "^CVE-\\d{4}-\\d{4,7}$") String id,
        @NotNull Ecosystem ecosystem,
        @NotBlank @Size(max = 214) @Pattern(regexp = "^[A-Za-z0-9@/._:+~-]{1,214}$") String packageName,
        @NotEmpty @Size(max = 20) List<@Valid VersionRange> affected,
        @NotNull Severity severity,
        @NotBlank @Size(max = 500) String summary,
        @NotBlank @Size(max = 300) @Pattern(regexp = "^https://[A-Za-z0-9./?=&_%#-]+$") String referenceUrl,
        LocalDate publishedOn) {

    public Advisory {
        affected = affected == null ? List.of() : List.copyOf(affected);
        if (packageName != null && ecosystem != null) {
            packageName = ecosystem.normalizeName(packageName);
        }
    }
}
