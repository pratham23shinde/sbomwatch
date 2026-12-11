package dev.sbomwatch.advisory.version;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class VersionComparatorTest {

    @ParameterizedTest(name = "{0} vs {1} is {2}")
    @CsvSource({
            "2.15.0, 2.14.1, 1",
            "2.14.1, 2.15.0, -1",
            "10, 9, 1",
            "1.10.0, 1.9.9, 1",
            "4.17.21, 4.17.20, 1",
            "v4.17.21, 4.17.20, 1",
            "1.0, 1.0.0, 0",
            "1.0.0+build5, 1.0.0, 0",
            "2.0-beta9, 2.0, -1",
            "2.0.0-rc.1, 2.0.0, -1",
            "2.31.0a1, 2.31.0, -1",
            "2.0.0a1, 1.26.18, 1",
            "1.0.Final, 1.0, 0",
            "2.12.6.1, 2.12.6, 1",
            "2.0.7, 2.0.0a1, 1"
    })
    void ordersVersionsAcrossEcosystemStyles(String left, String right, int sign) {
        int result = VersionComparator.compare(left, right);
        assertThat(Integer.signum(result)).isEqualTo(sign);
    }

    @Test
    void comparisonIsAntisymmetric() {
        String[][] pairs = {{"1.2.3", "1.2.4"}, {"2.0-beta9", "2.0"}, {"5.3.17", "5.3.18"}};
        for (String[] pair : pairs) {
            assertThat(Integer.signum(VersionComparator.compare(pair[0], pair[1])))
                    .isEqualTo(-Integer.signum(VersionComparator.compare(pair[1], pair[0])));
        }
    }
}
