package dev.sbomwatch.inventory.web;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Tells the console what the presented key may do. It returns roles only, never the key. */
@RestController
public class SessionController {

    public record Session(boolean viewer, boolean writer) {
    }

    @GetMapping("/api/session")
    public Session session(Authentication authentication) {
        List<String> roles = authentication.getAuthorities().stream().map(GrantedAuthority::getAuthority).toList();
        return new Session(roles.contains("ROLE_VIEWER"), roles.contains("ROLE_WRITER"));
    }
}
