package dev.sbomwatch.inventory.web;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SourceNameTest {

    @Test
    void pathsAndControlCharactersAreRemoved() {
        assertThat(ServiceController.sourceName("../../etc/passwd")).doesNotContain("/").doesNotContain("\\");
        assertThat(ServiceController.sourceName("pom\u0000.xml")).isEqualTo("pom.xml");
    }

    @Test
    void longNamesAreCutAndBlankNamesGetAFallback() {
        assertThat(ServiceController.sourceName("a".repeat(500))).hasSize(120);
        assertThat(ServiceController.sourceName("   ")).isEqualTo("upload");
        assertThat(ServiceController.sourceName(null)).isEqualTo("upload");
    }
}
