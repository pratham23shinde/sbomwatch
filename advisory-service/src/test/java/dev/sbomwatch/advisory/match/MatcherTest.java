package dev.sbomwatch.advisory.match;

import dev.sbomwatch.advisory.catalogue.AdvisoryCatalogue;
import dev.sbomwatch.advisory.catalogue.SeedLoader;
import dev.sbomwatch.advisory.model.Ecosystem;
import dev.sbomwatch.advisory.model.Severity;
import jakarta.validation.Validation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class MatcherTest {

    private Matcher matcher;

    @BeforeEach
    void loadSnapshot() throws Exception {
        var catalogue = new AdvisoryCatalogue();
        new SeedLoader(catalogue, Validation.buildDefaultValidatorFactory().getValidator(),
                new ClassPathResource("advisories/seed.json"))
                .load(new ClassPathResource("advisories/seed.json").getInputStream());
        matcher = new Matcher(catalogue);
    }

    @Test
    void vulnerableLog4jIsMatchedWithItsFix() {
        var matches = matcher.match(List.of(new Matcher.Query(Ecosystem.MAVEN,
                "org.apache.logging.log4j:log4j-core", "2.14.1")));
        assertThat(matches).hasSize(1);
        assertThat(matches.get(0).advisoryId()).isEqualTo("CVE-2021-44228");
        assertThat(matches.get(0).severity()).isEqualTo(Severity.CRITICAL);
        assertThat(matches.get(0).fixedVersion()).isEqualTo("2.15.0");
    }

    @Test
    void fixedLog4jIsNotMatched() {
        assertThat(matcher.match(List.of(new Matcher.Query(Ecosystem.MAVEN,
                "org.apache.logging.log4j:log4j-core", "2.15.0")))).isEmpty();
    }

    @Test
    void npmNameIsMatchedRegardlessOfCase() {
        assertThat(matcher.match(List.of(new Matcher.Query(Ecosystem.NPM, "Lodash", "4.17.20")))).hasSize(1);
    }

    @Test
    void pypiNameIsNormalisedBeforeLookup() {
        assertThat(matcher.match(List.of(new Matcher.Query(Ecosystem.PYPI, "Requests", "2.30.0")))).hasSize(1);
    }

    @Test
    void sameNameInAnotherEcosystemDoesNotMatch() {
        assertThat(matcher.match(List.of(new Matcher.Query(Ecosystem.NPM, "requests", "2.30.0")))).isEmpty();
    }

    @Test
    void unknownPackagesMatchNothing() {
        assertThat(matcher.match(List.of(new Matcher.Query(Ecosystem.NPM, "left-pad", "1.0.0")))).isEmpty();
    }
}
