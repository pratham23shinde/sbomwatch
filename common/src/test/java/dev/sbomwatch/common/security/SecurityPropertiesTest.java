package dev.sbomwatch.common.security;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SecurityPropertiesTest {

    @Test
    void keysMustBeDistinct() {
        assertThatThrownBy(() -> new SecurityProperties(
                "same-key-0123456789abcdefghijklmnopq",
                "same-key-0123456789abcdefghijklmnopq",
                "internal-key-0123456789abcdefghijklmn",
                300))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
