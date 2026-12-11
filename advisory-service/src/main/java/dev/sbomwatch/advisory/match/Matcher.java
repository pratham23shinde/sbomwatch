package dev.sbomwatch.advisory.match;

import dev.sbomwatch.advisory.catalogue.AdvisoryCatalogue;
import dev.sbomwatch.advisory.model.Advisory;
import dev.sbomwatch.advisory.model.AffectedRanges;
import dev.sbomwatch.advisory.model.Ecosystem;
import dev.sbomwatch.advisory.model.Match;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/** Matches package versions against the catalogue. Pure lookup and comparison, no I/O. */
@Service
public class Matcher {

    public record Query(Ecosystem ecosystem, String name, String version) {
    }

    private final AdvisoryCatalogue catalogue;

    public Matcher(AdvisoryCatalogue catalogue) {
        this.catalogue = catalogue;
    }

    public List<Match> match(List<Query> queries) {
        List<Match> matches = new ArrayList<>();
        for (Query query : queries) {
            String name = query.ecosystem().normalizeName(query.name());
            for (Advisory advisory : catalogue.forPackage(query.ecosystem(), name)) {
                AffectedRanges.hit(advisory.affected(), query.version()).ifPresent(hit -> matches.add(new Match(
                        query.ecosystem().name(),
                        name,
                        query.version(),
                        advisory.id(),
                        advisory.severity(),
                        hit.fixedVersion(),
                        advisory.summary(),
                        advisory.referenceUrl())));
            }
        }
        return matches;
    }
}
