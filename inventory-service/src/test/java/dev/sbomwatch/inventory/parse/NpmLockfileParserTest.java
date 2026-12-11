package dev.sbomwatch.inventory.parse;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.sbomwatch.inventory.domain.Ecosystem;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class NpmLockfileParserTest {

    private final ObjectMapper json = new ObjectMapper();

    @Test
    void readsLockfileVersionThreePackagesIncludingScopedAndNested() throws Exception {
        String lock = """
                {"name":"shop","lockfileVersion":3,"packages":{
                  "":{"name":"shop","version":"1.0.0"},
                  "node_modules/lodash":{"version":"4.17.20"},
                  "node_modules/@angular/core":{"version":"17.0.0"},
                  "node_modules/axios/node_modules/follow-redirects":{"version":"1.15.2"},
                  "node_modules/local-tool":{"version":"0.1.0","link":true},
                  "packages/shared":{"version":"0.0.1"}
                }}
                """;
        ParseResult result = NpmLockfileParser.parse(json.readTree(lock));

        assertThat(result.components()).extracting(ParsedComponent::name)
                .containsExactlyInAnyOrder("lodash", "@angular/core", "follow-redirects");
        assertThat(result.components()).allMatch(c -> c.ecosystem() == Ecosystem.NPM);
        assertThat(result.skipped()).isEqualTo(2);
    }

    @Test
    void readsLegacyLockfileVersionOneDependencyTree() throws Exception {
        String lock = """
                {"lockfileVersion":1,"dependencies":{
                  "minimist":{"version":"1.2.5"},
                  "mocha":{"version":"10.0.0","dependencies":{"debug":{"version":"4.3.4"}}}
                }}
                """;
        ParseResult result = NpmLockfileParser.parse(json.readTree(lock));
        assertThat(result.components()).extracting(ParsedComponent::name)
                .containsExactlyInAnyOrder("minimist", "mocha", "debug");
    }

    @Test
    void versionsThatAreNotPlainReleasesAreSkipped() throws Exception {
        String lock = """
                {"lockfileVersion":3,"packages":{
                  "node_modules/bad":{"version":"1.0.0 OR 1=1"},
                  "node_modules/git-thing":{"version":"git+https://example.com/x.git"},
                  "node_modules/ok":{"version":"2.0.0"}
                }}
                """;
        ParseResult result = NpmLockfileParser.parse(json.readTree(lock));
        assertThat(result.components()).extracting(ParsedComponent::name).containsExactly("ok");
        assertThat(result.skipped()).isEqualTo(2);
    }
}
