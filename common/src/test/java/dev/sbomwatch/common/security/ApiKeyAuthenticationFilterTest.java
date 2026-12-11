package dev.sbomwatch.common.security;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.core.GrantedAuthority;

import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class ApiKeyAuthenticationFilterTest {

    private static final SecurityProperties KEYS = new SecurityProperties(
            "viewer-key-0123456789abcdefghijklmnop",
            "writer-key-0123456789abcdefghijklmnop",
            "internal-key-0123456789abcdefghijklmn",
            300);

    private final ApiKeyAuthenticationFilter filter = new ApiKeyAuthenticationFilter(KEYS);

    private Set<String> rolesFor(String apiKey, String internalKey) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/x");
        if (apiKey != null) request.addHeader(ApiKeyAuthenticationFilter.API_KEY_HEADER, apiKey);
        if (internalKey != null) request.addHeader(ApiKeyAuthenticationFilter.INTERNAL_KEY_HEADER, internalKey);
        return filter.authoritiesFor(request).stream().map(GrantedAuthority::getAuthority).collect(Collectors.toSet());
    }

    @Test
    void writerKeyCarriesViewerAndWriter() {
        assertThat(rolesFor("writer-key-0123456789abcdefghijklmnop", null))
                .containsExactlyInAnyOrder("ROLE_VIEWER", "ROLE_WRITER");
    }

    @Test
    void viewerKeyCarriesViewerOnly() {
        assertThat(rolesFor("viewer-key-0123456789abcdefghijklmnop", null)).containsExactly("ROLE_VIEWER");
    }

    @Test
    void internalKeyCarriesInternalOnly() {
        assertThat(rolesFor(null, "internal-key-0123456789abcdefghijklmn")).containsExactly("ROLE_INTERNAL");
    }

    @Test
    void unknownOrMissingKeysGrantNothing() {
        assertThat(rolesFor(null, null)).isEmpty();
        assertThat(rolesFor("guess", null)).isEmpty();
        assertThat(rolesFor("viewer-key-0123456789abcdefghijklmnoX", null)).isEmpty();
    }

    @Test
    void overlongKeyIsRejectedBeforeComparison() {
        assertThat(rolesFor("x".repeat(600), null)).isEmpty();
    }
}
