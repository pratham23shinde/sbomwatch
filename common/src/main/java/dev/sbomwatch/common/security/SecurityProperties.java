package dev.sbomwatch.common.security;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Keys come from the environment and are never defaulted. A service that starts without them
 * fails at startup, which is the point: there is no open mode.
 */
@Validated
@ConfigurationProperties(prefix = "sbomwatch.security")
public record SecurityProperties(
        @NotBlank @Size(min = 32, max = 256) String viewerKey,
        @NotBlank @Size(min = 32, max = 256) String writerKey,
        @NotBlank @Size(min = 32, max = 256) String internalKey,
        @Min(10) @Max(100_000) @DefaultValue("300") int rateLimitPerMinute) {

    public SecurityProperties {
        if (viewerKey != null && (viewerKey.equals(writerKey) || viewerKey.equals(internalKey))
                || writerKey != null && writerKey.equals(internalKey)) {
            throw new IllegalArgumentException("sbomwatch.security keys must be different from each other");
        }
    }
}
