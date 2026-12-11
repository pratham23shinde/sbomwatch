package dev.sbomwatch.inventory.parse;

import com.fasterxml.jackson.databind.JsonNode;
import dev.sbomwatch.inventory.domain.Ecosystem;
import dev.sbomwatch.inventory.domain.SnapshotFormat;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/** Reads package-lock.json, lockfile versions 1 to 3. Local links and git sources are skipped. */
final class NpmLockfileParser {

    private NpmLockfileParser() {
    }

    static ParseResult parse(JsonNode root) {
        Map<String, ParsedComponent> found = new LinkedHashMap<>();
        int[] skipped = {0};
        JsonNode packages = root.get("packages");
        if (packages != null && packages.isObject()) {
            Iterator<Map.Entry<String, JsonNode>> fields = packages.fields();
            while (fields.hasNext()) {
                Map.Entry<String, JsonNode> entry = fields.next();
                String path = entry.getKey();
                if (path.isEmpty()) {
                    continue; // the project itself
                }
                int at = path.lastIndexOf("node_modules/");
                if (at < 0) {
                    skipped[0]++;
                    continue;
                }
                add(found, skipped, path.substring(at + "node_modules/".length()), entry.getValue());
            }
        } else if (root.get("dependencies") != null) {
            walkV1(root.get("dependencies"), found, skipped);
        }
        return new ParseResult(SnapshotFormat.NPM_LOCKFILE, found.values().stream().toList(), skipped[0]);
    }

    private static void walkV1(JsonNode dependencies, Map<String, ParsedComponent> found, int[] skipped) {
        Iterator<Map.Entry<String, JsonNode>> fields = dependencies.fields();
        while (fields.hasNext()) {
            Map.Entry<String, JsonNode> entry = fields.next();
            add(found, skipped, entry.getKey(), entry.getValue());
            if (entry.getValue().has("dependencies")) {
                walkV1(entry.getValue().get("dependencies"), found, skipped);
            }
        }
    }

    private static void add(Map<String, ParsedComponent> found, int[] skipped, String name, JsonNode node) {
        JsonNode version = node.get("version");
        if (node.path("link").asBoolean(false) || version == null || !version.isTextual()) {
            skipped[0]++;
            return;
        }
        String cleanName = Ecosystem.NPM.normalizeName(name);
        String cleanVersion = version.asText();
        if (!Limits.validNpmName(cleanName) || !Limits.validVersion(cleanVersion)) {
            skipped[0]++;
            return;
        }
        String purl = "pkg:npm/" + cleanName.replace("@", "%40") + "@" + cleanVersion;
        found.putIfAbsent(Ecosystem.NPM + "|" + cleanName + "|" + cleanVersion,
                new ParsedComponent(Ecosystem.NPM, cleanName, cleanVersion, purl));
    }
}
