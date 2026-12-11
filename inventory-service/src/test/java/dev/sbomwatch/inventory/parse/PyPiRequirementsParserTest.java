package dev.sbomwatch.inventory.parse;

import dev.sbomwatch.inventory.domain.Ecosystem;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PyPiRequirementsParserTest {

    @Test
    void readsExactPinsAndNormalisesNames() {
        String text = """
                # runtime
                Requests==2.30.0
                urllib3[socks] == 2.0.2  ; python_version >= "3.8"
                zope_interface.base==6.0   # trailing comment
                """;
        ParseResult result = PyPiRequirementsParser.parse(text);

        assertThat(result.components()).extracting(ParsedComponent::name)
                .containsExactly("requests", "urllib3", "zope-interface-base");
        assertThat(result.components()).allMatch(c -> c.ecosystem() == Ecosystem.PYPI);
        assertThat(result.skipped()).isZero();
    }

    @Test
    void rangesOptionsUrlsAndDirectReferencesAreSkipped() {
        String text = """
                requests>=2.0
                flask
                -r other.txt
                git+https://example.com/pkg.git
                pkg @ https://example.com/pkg.whl
                """;
        ParseResult result = PyPiRequirementsParser.parse(text);
        assertThat(result.components()).isEmpty();
        assertThat(result.skipped()).isEqualTo(5);
    }
}
