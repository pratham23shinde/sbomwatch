package dev.sbomwatch.inventory.parse;

import dev.sbomwatch.common.web.ApiException;
import dev.sbomwatch.inventory.domain.SnapshotFormat;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SbomParserTest {

    private static byte[] bytes(String s) {
        return s.getBytes(StandardCharsets.UTF_8);
    }

    @Test
    void detectsTheFormatFromContentNotFromTheFileName() {
        ParseResult cyclone = SbomParser.parse(bytes("{\"bomFormat\":\"CycloneDX\",\"components\":[{\"purl\":\"pkg:npm/a@1.0.0\"}]}"), 10);
        ParseResult lock = SbomParser.parse(bytes("{\"lockfileVersion\":3,\"packages\":{\"node_modules/a\":{\"version\":\"1.0.0\"}}}"), 10);
        ParseResult pom = SbomParser.parse(bytes("<project><version>1</version></project>"), 10);
        ParseResult txt = SbomParser.parse(bytes("requests==2.30.0\n"), 10);

        assertThat(cyclone.format()).isEqualTo(SnapshotFormat.CYCLONEDX_JSON);
        assertThat(lock.format()).isEqualTo(SnapshotFormat.NPM_LOCKFILE);
        assertThat(pom.format()).isEqualTo(SnapshotFormat.MAVEN_POM);
        assertThat(txt.format()).isEqualTo(SnapshotFormat.PYPI_REQUIREMENTS);
    }

    @Test
    void unknownFilesAreUnsupportedMediaType() {
        assertThatThrownBy(() -> SbomParser.parse(bytes("{\"hello\":\"world\"}"), 10))
                .isInstanceOf(ApiException.class)
                .satisfies(e -> assertThat(((ApiException) e).status()).isEqualTo(HttpStatus.UNSUPPORTED_MEDIA_TYPE));
        assertThatThrownBy(() -> SbomParser.parse(new byte[]{0x7f, 0x45, 0x4c, 0x46, 0x00, 0x01}, 10))
                .isInstanceOf(ApiException.class);
    }

    @Test
    void emptyFilesAreBadRequests() {
        assertThatThrownBy(() -> SbomParser.parse(new byte[0], 10))
                .isInstanceOf(ApiException.class)
                .satisfies(e -> assertThat(((ApiException) e).status()).isEqualTo(HttpStatus.BAD_REQUEST));
    }

    @Test
    void brokenJsonIsUnprocessableWithoutInternals() {
        assertThatThrownBy(() -> SbomParser.parse(bytes("{\"lockfileVersion\": 3, \"packages\": {"), 10))
                .isInstanceOf(ApiException.class)
                .hasMessage("The JSON file could not be read");
    }

    @Test
    void tooManyPackagesAreRefused() {
        String lines = "a==1.0.0\nb==1.0.0\nc==1.0.0\n";
        assertThatThrownBy(() -> SbomParser.parse(bytes(lines), 2))
                .isInstanceOf(ApiException.class)
                .satisfies(e -> assertThat(((ApiException) e).status()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY));
    }
}
