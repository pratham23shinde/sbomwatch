package dev.sbomwatch.advisory.catalogue;

import dev.sbomwatch.advisory.model.Ecosystem;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class SeedLoaderTest {

    @Test
    void bundledSnapshotLoadsCompletelyWithUniqueIds() throws Exception {
        var catalogue = new AdvisoryCatalogue();
        var validator = jakarta.validation.Validation.buildDefaultValidatorFactory().getValidator();
        var loader = new SeedLoader(catalogue, validator, new ClassPathResource("advisories/seed.json"));

        int loaded = loader.load(new ClassPathResource("advisories/seed.json").getInputStream());

        assertThat(loaded).isEqualTo(catalogue.size()).isGreaterThanOrEqualTo(9);
        assertThat(catalogue.find("CVE-2021-44228")).isPresent();
        assertThat(catalogue.forPackage(Ecosystem.MAVEN, "org.apache.logging.log4j:log4j-core")).hasSize(1);
        Set<String> ecosystems = catalogue.search(null, null, null, null).stream()
                .map(a -> a.ecosystem().name()).collect(Collectors.toSet());
        assertThat(ecosystems).containsExactlyInAnyOrder("NPM", "MAVEN", "PYPI");
    }
}
