package dev.sbomwatch.common.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.List;

/**
 * Reads the key headers and grants roles. Keys are compared as SHA-256 digests with
 * {@link MessageDigest#isEqual}, so the comparison takes the same time whatever the input.
 * A wrong key grants nothing; it does not say whether the key was close.
 */
public class ApiKeyAuthenticationFilter extends OncePerRequestFilter {

    public static final String API_KEY_HEADER = "X-Api-Key";
    public static final String INTERNAL_KEY_HEADER = "X-Internal-Key";
    static final String VIEWER = "ROLE_VIEWER";
    static final String WRITER = "ROLE_WRITER";
    static final String INTERNAL = "ROLE_INTERNAL";

    private static final int MAX_KEY_LENGTH = 512;

    private final byte[] viewerDigest;
    private final byte[] writerDigest;
    private final byte[] internalDigest;

    public ApiKeyAuthenticationFilter(SecurityProperties properties) {
        this.viewerDigest = digest(properties.viewerKey());
        this.writerDigest = digest(properties.writerKey());
        this.internalDigest = digest(properties.internalKey());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        List<GrantedAuthority> authorities = authoritiesFor(request);
        if (!authorities.isEmpty()) {
            SecurityContextHolder.getContext().setAuthentication(
                    UsernamePasswordAuthenticationToken.authenticated("api-key", null, authorities));
        }
        chain.doFilter(request, response);
    }

    /** A writer key also carries the viewer role; the internal key carries only the internal role. */
    List<GrantedAuthority> authoritiesFor(HttpServletRequest request) {
        String internalKey = request.getHeader(INTERNAL_KEY_HEADER);
        if (internalKey != null && matches(internalKey, internalDigest)) {
            return List.of(new SimpleGrantedAuthority(INTERNAL));
        }
        String key = request.getHeader(API_KEY_HEADER);
        if (key == null) {
            return List.of();
        }
        if (matches(key, writerDigest)) {
            return List.of(new SimpleGrantedAuthority(VIEWER), new SimpleGrantedAuthority(WRITER));
        }
        if (matches(key, viewerDigest)) {
            return List.of(new SimpleGrantedAuthority(VIEWER));
        }
        return List.of();
    }

    static boolean matches(String presented, byte[] expectedDigest) {
        if (presented.length() > MAX_KEY_LENGTH) {
            return false;
        }
        return MessageDigest.isEqual(digest(presented), expectedDigest);
    }

    private static byte[] digest(String value) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is required by the JDK", e);
        }
    }
}
