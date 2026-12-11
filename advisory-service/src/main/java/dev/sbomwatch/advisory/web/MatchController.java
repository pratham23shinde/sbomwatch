package dev.sbomwatch.advisory.web;

import dev.sbomwatch.advisory.match.Matcher;
import dev.sbomwatch.advisory.model.Ecosystem;
import dev.sbomwatch.advisory.model.Match;
import dev.sbomwatch.advisory.model.VersionPattern;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Internal: only the inventory service may call this, with the internal key. */
@RestController
public class MatchController {

    public static final int MAX_QUERIES = 5000;

    public record PackageVersion(
            @NotNull Ecosystem ecosystem,
            @NotBlank @Size(max = 214) @Pattern(regexp = "^[A-Za-z0-9@/._:+~-]{1,214}$") String name,
            @NotBlank @Pattern(regexp = VersionPattern.REGEX) String version) {
    }

    public record MatchRequest(@NotEmpty @Size(max = MAX_QUERIES) List<@Valid PackageVersion> packages) {
    }

    public record MatchResponse(List<Match> matches) {
    }

    private final Matcher matcher;

    public MatchController(Matcher matcher) {
        this.matcher = matcher;
    }

    @PostMapping("/internal/match")
    public MatchResponse match(@Valid @RequestBody MatchRequest request) {
        List<Matcher.Query> queries = request.packages().stream()
                .map(p -> new Matcher.Query(p.ecosystem(), p.name(), p.version()))
                .toList();
        return new MatchResponse(matcher.match(queries));
    }
}
