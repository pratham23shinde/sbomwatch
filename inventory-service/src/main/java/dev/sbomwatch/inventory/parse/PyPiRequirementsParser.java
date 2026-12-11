package dev.sbomwatch.inventory.parse;

import dev.sbomwatch.inventory.domain.Ecosystem;
import dev.sbomwatch.inventory.domain.SnapshotFormat;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reads requirements.txt. Only exact pins (name==version) count; ranges and unpinned lines are skipped and counted. */
final class PyPiRequirementsParser {

    private static final Pattern PINNED = Pattern.compile(
            "^([A-Za-z0-9][A-Za-z0-9._-]*)\\s*(?:\\[[^]]*])?\\s*==\\s*([0-9A-Za-z][0-9A-Za-z._+!-]*)$");

    private PyPiRequirementsParser() {
    }

    static ParseResult parse(String text) {
        Map<String, ParsedComponent> found = new LinkedHashMap<>();
        int skipped = 0;
        for (String raw : text.split("\\R")) {
            String line = raw;
            int hash = line.indexOf('#');
            if (hash >= 0) {
                line = line.substring(0, hash);
            }
            int marker = line.indexOf(';');
            if (marker >= 0) {
                line = line.substring(0, marker);
            }
            line = line.trim();
            if (line.isEmpty()) {
                continue;
            }
            if (line.startsWith("-") || line.contains("://") || line.contains(" @ ")) {
                skipped++;
                continue;
            }
            Matcher m = PINNED.matcher(line);
            if (!m.matches()) {
                skipped++;
                continue;
            }
            String name = Ecosystem.PYPI.normalizeName(m.group(1));
            String version = m.group(2);
            if (!Limits.validPypiName(name) || !Limits.validVersion(version)) {
                skipped++;
                continue;
            }
            String purl = "pkg:pypi/" + name + "@" + version;
            found.putIfAbsent(Ecosystem.PYPI + "|" + name + "|" + version,
                    new ParsedComponent(Ecosystem.PYPI, name, version, purl));
        }
        return new ParseResult(SnapshotFormat.PYPI_REQUIREMENTS, found.values().stream().toList(), skipped);
    }
}
