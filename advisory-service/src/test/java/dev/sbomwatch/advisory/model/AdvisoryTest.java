package dev.sbomwatch.advisory.model;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AdvisoryTest {

    private static final Validator VALIDATOR;

    static {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            VALIDATOR = factory.getValidator();
        }
    }

    private static Advisory valid() {
        return new Advisory("CVE-2024-0001", Ecosystem.NPM, "Left-Pad", List.of(new VersionRange("0", "1.0.1")),
                Severity.HIGH, "A summary.", "https://nvd.nist.gov/vuln/detail/CVE-2024-0001", null);
    }

    @Test
    void npmNamesAreNormalisedToLowerCase() {
        assertThat(valid().packageName()).isEqualTo("left-pad");
    }

    @Test
    void validAdvisoryHasNoViolations() {
        assertThat(VALIDATOR.validate(valid())).isEmpty();
    }

    @Test
    void referenceMustBeHttps() {
        var bad = new Advisory("CVE-2024-0001", Ecosystem.NPM, "x", List.of(new VersionRange("0", null)),
                Severity.LOW, "s", "http://example.com/x", null);
        assertThat(VALIDATOR.validate(bad)).isNotEmpty();
    }

    @Test
    void idMustBeACveIdentifier() {
        var bad = new Advisory("drop table", Ecosystem.NPM, "x", List.of(new VersionRange("0", null)),
                Severity.LOW, "s", "https://nvd.nist.gov/vuln/detail/CVE-2024-1", null);
        assertThat(VALIDATOR.validate(bad)).isNotEmpty();
    }

    @Test
    void versionsWithSpacesOrScriptsAreRefused() {
        assertThat(VALIDATOR.validate(new VersionRange("1.0 <script>", null))).isNotEmpty();
    }

    @Test
    void pypiNamesFollowPep503Normalisation() {
        assertThat(Ecosystem.PYPI.normalizeName("Zope_Interface.Base")).isEqualTo("zope-interface-base");
    }
}
