package dev.sbomwatch.advisory.catalogue;

import dev.sbomwatch.advisory.model.Advisory;
import dev.sbomwatch.advisory.model.Ecosystem;
import dev.sbomwatch.common.web.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * The advisory records, in memory. Writers add to it; nothing removes an advisory, because a
 * withdrawn advisory still explains why an old exposure existed. The size is capped so a
 * flood of writes cannot exhaust memory.
 */
@Component
public class AdvisoryCatalogue {

    public static final int MAX_ADVISORIES = 10_000;

    private final Map<String, Advisory> byId = new LinkedHashMap<>();
    private final Map<String, List<Advisory>> byPackage = new LinkedHashMap<>();

    public synchronized void add(Advisory advisory) {
        if (byId.containsKey(advisory.id())) {
            throw new ApiException(HttpStatus.CONFLICT, advisory.id() + " is already in the catalogue");
        }
        if (byId.size() >= MAX_ADVISORIES) {
            throw new ApiException(HttpStatus.INSUFFICIENT_STORAGE, "The catalogue is full");
        }
        byId.put(advisory.id(), advisory);
        byPackage.computeIfAbsent(key(advisory.ecosystem(), advisory.packageName()), k -> new ArrayList<>()).add(advisory);
    }

    public synchronized Optional<Advisory> find(String id) {
        return Optional.ofNullable(byId.get(id));
    }

    public synchronized List<Advisory> forPackage(Ecosystem ecosystem, String normalizedName) {
        return List.copyOf(byPackage.getOrDefault(key(ecosystem, normalizedName), List.of()));
    }

    /** Filtered, most severe first, then newest. */
    public synchronized List<Advisory> search(Ecosystem ecosystem, String packageName, dev.sbomwatch.advisory.model.Severity severity, String text) {
        String needle = text == null ? "" : text.trim().toLowerCase(Locale.ROOT);
        String pkg = packageName == null || packageName.isBlank() ? null : packageName.trim();
        return byId.values().stream()
                .filter(a -> ecosystem == null || a.ecosystem() == ecosystem)
                .filter(a -> pkg == null || a.packageName().contains(ecosystem == null
                        ? pkg.toLowerCase(Locale.ROOT) : a.ecosystem().normalizeName(pkg)))
                .filter(a -> severity == null || a.severity() == severity)
                .filter(a -> needle.isEmpty() || a.id().toLowerCase(Locale.ROOT).contains(needle)
                        || a.summary().toLowerCase(Locale.ROOT).contains(needle)
                        || a.packageName().contains(needle))
                .sorted(Comparator.comparing((Advisory a) -> a.severity().ordinal())
                        .thenComparing(a -> a.publishedOn() == null ? java.time.LocalDate.MIN : a.publishedOn(),
                                Comparator.reverseOrder()))
                .toList();
    }

    public synchronized int size() {
        return byId.size();
    }

    private static String key(Ecosystem ecosystem, String name) {
        return ecosystem.name() + ":" + name;
    }
}
