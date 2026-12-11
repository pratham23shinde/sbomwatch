package dev.sbomwatch.inventory.parse;

import dev.sbomwatch.common.web.ApiException;
import dev.sbomwatch.inventory.domain.Ecosystem;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MavenPomParserTest {

    private static byte[] bytes(String s) {
        return s.getBytes(StandardCharsets.UTF_8);
    }

    @Test
    void resolvesPropertiesAndSkipsTestScope() {
        String pom = """
                <project xmlns="http://maven.apache.org/POM/4.0.0">
                  <modelVersion>4.0.0</modelVersion>
                  <groupId>shop</groupId>
                  <artifactId>api</artifactId>
                  <version>1.0.0</version>
                  <properties>
                    <log4j.version>2.14.1</log4j.version>
                  </properties>
                  <dependencies>
                    <dependency>
                      <groupId>org.apache.logging.log4j</groupId>
                      <artifactId>log4j-core</artifactId>
                      <version>${log4j.version}</version>
                    </dependency>
                    <dependency>
                      <groupId>junit</groupId>
                      <artifactId>junit</artifactId>
                      <version>4.13.2</version>
                      <scope>test</scope>
                    </dependency>
                    <dependency>
                      <groupId>shop</groupId>
                      <artifactId>api</artifactId>
                      <version>${project.version}</version>
                    </dependency>
                  </dependencies>
                </project>
                """;
        ParseResult result = MavenPomParser.parse(bytes(pom));

        assertThat(result.components()).extracting(ParsedComponent::name)
                .containsExactly("org.apache.logging.log4j:log4j-core", "shop:api");
        assertThat(result.components().get(0).version()).isEqualTo("2.14.1");
        assertThat(result.components().get(0).ecosystem()).isEqualTo(Ecosystem.MAVEN);
        assertThat(result.skipped()).isEqualTo(1);
    }

    @Test
    void unresolvedVersionsFromParentsAreSkippedNotGuessed() {
        String pom = """
                <project><dependencies><dependency>
                  <groupId>g</groupId><artifactId>a</artifactId>
                </dependency></dependencies></project>
                """;
        ParseResult result = MavenPomParser.parse(bytes(pom));
        assertThat(result.components()).isEmpty();
        assertThat(result.skipped()).isEqualTo(1);
    }

    @Test
    void doctypeDeclarationsAreRefusedSoNoEntityIsEverResolved() {
        String xxe = """
                <?xml version="1.0"?>
                <!DOCTYPE project [<!ENTITY xxe SYSTEM "file:///etc/passwd">]>
                <project><version>&xxe;</version></project>
                """;
        assertThatThrownBy(() -> MavenPomParser.parse(bytes(xxe)))
                .isInstanceOf(ApiException.class)
                .hasMessage("The pom.xml could not be read as XML");
    }

    @Test
    void entityExpansionBombsAreRefused() {
        String bomb = """
                <?xml version="1.0"?>
                <!DOCTYPE lolz [
                  <!ENTITY lol "lol">
                  <!ENTITY lol2 "&lol;&lol;&lol;&lol;&lol;&lol;&lol;&lol;&lol;&lol;">
                ]>
                <project><version>&lol2;</version></project>
                """;
        assertThatThrownBy(() -> MavenPomParser.parse(bytes(bomb))).isInstanceOf(ApiException.class);
    }

    @Test
    void aXmlThatIsNotAPomIsRejected() {
        assertThatThrownBy(() -> MavenPomParser.parse(bytes("<feed><entry/></feed>")))
                .isInstanceOf(ApiException.class)
                .hasMessage("This XML is not a Maven pom.xml");
    }
}
