package dev.sbomwatch.inventory.parse;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.sbomwatch.inventory.domain.Ecosystem;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CycloneDxParserTest {

    private final ObjectMapper json = new ObjectMapper();

    @Test
    void readsEveryEcosystemFromPackageUrls() throws Exception {
        String bom = """
                {"bomFormat":"CycloneDX","specVersion":"1.5","components":[
                  {"type":"library","purl":"pkg:maven/org.apache.logging.log4j/log4j-core@2.14.1?type=jar"},
                  {"type":"library","purl":"pkg:npm/%40angular/core@17.0.0"},
                  {"type":"library","purl":"pkg:npm/lodash@4.17.20"},
                  {"type":"library","purl":"pkg:pypi/Requests@2.30.0"},
                  {"type":"library","name":"no-purl","version":"1.0.0"},
                  {"type":"library","purl":"pkg:golang/example.com/x@1.0.0"},
                  {"type":"library","purl":"pkg:npm/plus-one@1.0.0%2Bbuild5"}
                ]}
                """;
        ParseResult result = CycloneDxParser.parse(json.readTree(bom), 100);

        assertThat(result.components()).extracting(ParsedComponent::name)
                .containsExactly("org.apache.logging.log4j:log4j-core", "@angular/core", "lodash", "requests", "plus-one");
        assertThat(result.components().get(1).ecosystem()).isEqualTo(Ecosystem.NPM);
        assertThat(result.components().get(4).version()).isEqualTo("1.0.0+build5");
        assertThat(result.skipped()).isEqualTo(2);
    }

    @Test
    void componentCountIsCapped() throws Exception {
        String bom = """
                {"bomFormat":"CycloneDX","components":[
                  {"purl":"pkg:npm/a@1.0.0"},{"purl":"pkg:npm/b@1.0.0"},{"purl":"pkg:npm/c@1.0.0"}
                ]}
                """;
        assertThat(CycloneDxParser.parse(json.readTree(bom), 2).components()).hasSize(2);
    }
}
