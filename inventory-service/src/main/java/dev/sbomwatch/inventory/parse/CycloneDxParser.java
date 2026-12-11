package dev.sbomwatch.inventory.parse;

import com.fasterxml.jackson.databind.JsonNode;
import dev.sbomwatch.inventory.domain.Ecosystem;
import dev.sbomwatch.inventory.domain.SnapshotFormat;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/** Reads a CycloneDX 1.4+ JSON SBOM. Components are identified by their package URL (purl). */
final class CycloneDxParser {

    private CycloneDxParser() {
    }

    static ParseResult parse(JsonNode root, int maxComponents) {
        Map<String, ParsedComponent> found = new LinkedHashMap<>();
        int skipped = 0;
        JsonNode components = root.get("components");
        if (components == null || !components.isArray()) {
            return new ParseResult(SnapshotFormat.CYCLONEDX_JSON, java.util.List.of(), 0);
        }
        for (JsonNode component : components) {
            if (found.size() >= maxComponents) {
                break;
            }
            ParsedComponent parsed = fromComponent(component);
            if (parsed == null) {
                skipped++;
                continue;
            }
            found.putIfAbsent(parsed.ecosystem() + "|" + parsed.name() + "|" + parsed.version(), parsed);
        }
        return new ParseResult(SnapshotFormat.CYCLONEDX_JSON, found.values().stream().toList(), skipped);
    }

    static ParsedComponent fromComponent(JsonNode component) {
        String purl = text(component.get("purl"));
        if (purl == null || !purl.startsWith("pkg:")) {
            return null;
        }
        String body = purl.substring(4);
        int query = body.indexOf('?');
        if (query >= 0) body = body.substring(0, query);
        int fragment = body.indexOf('#');
        if (fragment >= 0) body = body.substring(0, fragment);
        int at = body.lastIndexOf('@');
        String versionPart = at > body.indexOf('/') ? body.substring(at + 1) : null;
        String path = at > body.indexOf('/') ? body.substring(0, at) : body;
        int slash = path.indexOf('/');
        if (slash < 0) {
            return null;
        }
        Ecosystem ecosystem = Ecosystem.fromPurlType(path.substring(0, slash));
        if (ecosystem == null) {
            return null;
        }
        String[] segments = path.substring(slash + 1).split("/");
        String name;
        if (ecosystem == Ecosystem.MAVEN) {
            if (segments.length != 2) return null;
            name = decode(segments[0]) + ":" + decode(segments[1]);
        } else {
            name = segments.length == 1 ? decode(segments[0])
                    : decode(segments[0]) + "/" + decode(segments[segments.length - 1]);
        }
        String version = versionPart == null ? text(component.get("version")) : decode(versionPart);
        if (version == null) {
            return null;
        }
        String normalized = ecosystem.normalizeName(name);
        boolean validName = switch (ecosystem) {
            case NPM -> Limits.validNpmName(normalized);
            case MAVEN -> Limits.validMavenName(normalized);
            case PYPI -> Limits.validPypiName(normalized);
        };
        if (!validName || !Limits.validVersion(version)) {
            return null;
        }
        return new ParsedComponent(ecosystem, normalized, version, purl);
    }

    private static String decode(String value) {
        // A literal plus in a purl is not a space, so it is escaped before the generic decoder runs.
        return URLDecoder.decode(value.replace("+", "%2B"), StandardCharsets.UTF_8);
    }

    private static String text(JsonNode node) {
        return node == null || !node.isTextual() || node.asText().isBlank() ? null : node.asText().trim();
    }
}
