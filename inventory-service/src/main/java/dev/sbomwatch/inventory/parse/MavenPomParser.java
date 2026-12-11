package dev.sbomwatch.inventory.parse;

import dev.sbomwatch.inventory.domain.Ecosystem;
import dev.sbomwatch.inventory.domain.SnapshotFormat;
import dev.sbomwatch.common.web.ApiException;
import org.springframework.http.HttpStatus;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import java.io.ByteArrayInputStream;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads the direct dependencies in a pom.xml. Test-scoped dependencies are skipped because they
 * do not ship, and versions set in dependencyManagement or parents are skipped because they are
 * not written in this file. Transitive dependencies need a CycloneDX export.
 */
final class MavenPomParser {

    private static final Pattern PROPERTY = Pattern.compile("\\$\\{([^}]+)}");

    private MavenPomParser() {
    }

    static ParseResult parse(byte[] bytes) {
        Document doc = read(bytes);
        Element project = doc.getDocumentElement();
        if (!"project".equals(project.getNodeName())) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "This XML is not a Maven pom.xml");
        }
        Map<String, String> properties = new HashMap<>();
        Element propertiesEl = child(project, "properties");
        if (propertiesEl != null) {
            NodeList nodes = propertiesEl.getChildNodes();
            for (int i = 0; i < nodes.getLength(); i++) {
                if (nodes.item(i) instanceof Element e) {
                    properties.put(e.getNodeName(), e.getTextContent().trim());
                }
            }
        }
        String projectVersion = text(child(project, "version"));
        if (projectVersion == null) {
            projectVersion = text(child(child(project, "parent"), "version"));
        }
        if (projectVersion != null) {
            properties.put("project.version", projectVersion);
            properties.put("pom.version", projectVersion);
        }

        Map<String, ParsedComponent> found = new LinkedHashMap<>();
        int skipped = 0;
        Element dependencies = child(project, "dependencies");
        if (dependencies != null) {
            for (Element dep : elements(dependencies, "dependency")) {
                String scope = text(child(dep, "scope"));
                String groupId = resolve(text(child(dep, "groupId")), properties);
                String artifactId = resolve(text(child(dep, "artifactId")), properties);
                String version = resolve(text(child(dep, "version")), properties);
                if ("test".equals(scope) || groupId == null || artifactId == null || version == null) {
                    skipped++;
                    continue;
                }
                String name = groupId + ":" + artifactId;
                if (!Limits.validMavenName(name) || !Limits.validVersion(version)) {
                    skipped++;
                    continue;
                }
                String purl = "pkg:maven/" + groupId + "/" + artifactId + "@" + version;
                found.putIfAbsent(Ecosystem.MAVEN + "|" + name + "|" + version,
                        new ParsedComponent(Ecosystem.MAVEN, name, version, purl));
            }
        }
        return new ParseResult(SnapshotFormat.MAVEN_POM, found.values().stream().toList(), skipped);
    }

    /** Parses with DOCTYPE refused. Any XML problem is reported as an unprocessable file, with no detail. */
    static Document read(byte[] bytes) {
        try {
            return SecureXml.builder().parse(new ByteArrayInputStream(bytes));
        } catch (Exception e) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "The pom.xml could not be read as XML");
        }
    }

    private static String resolve(String value, Map<String, String> properties) {
        if (value == null) {
            return null;
        }
        String current = value;
        for (int depth = 0; depth < 5 && current.contains("${"); depth++) {
            Matcher m = PROPERTY.matcher(current);
            StringBuilder out = new StringBuilder();
            while (m.find()) {
                String replacement = properties.get(m.group(1));
                if (replacement == null) {
                    return null;
                }
                m.appendReplacement(out, Matcher.quoteReplacement(replacement));
            }
            m.appendTail(out);
            current = out.toString();
        }
        return current.contains("${") ? null : current;
    }

    private static String text(Element element) {
        if (element == null) {
            return null;
        }
        String value = element.getTextContent().trim();
        return value.isEmpty() ? null : value;
    }

    private static Element child(Element parent, String name) {
        if (parent == null) {
            return null;
        }
        for (Element e : elements(parent, name)) {
            return e;
        }
        return null;
    }

    private static Iterable<Element> elements(Element parent, String name) {
        java.util.List<Element> out = new java.util.ArrayList<>();
        NodeList nodes = parent.getChildNodes();
        for (int i = 0; i < nodes.getLength(); i++) {
            Node node = nodes.item(i);
            if (node instanceof Element e && name.equals(e.getNodeName())) {
                out.add(e);
            }
        }
        return out;
    }
}
