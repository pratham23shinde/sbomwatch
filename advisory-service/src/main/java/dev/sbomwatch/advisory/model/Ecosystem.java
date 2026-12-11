package dev.sbomwatch.advisory.model;

import java.util.Locale;

/** The package ecosystems SBOMwatch understands, with the purl type each one uses. */
public enum Ecosystem {
    NPM("npm"),
    MAVEN("maven"),
    PYPI("pypi");

    private final String purlType;

    Ecosystem(String purlType) {
        this.purlType = purlType;
    }

    public String purlType() {
        return purlType;
    }

    /**
     * Package names compare in one canonical form per ecosystem: npm and PyPI names are
     * case-insensitive (PyPI also treats _ and . as -), Maven coordinates are kept as written.
     */
    public String normalizeName(String name) {
        String trimmed = name.trim();
        return switch (this) {
            case NPM -> trimmed.toLowerCase(Locale.ROOT);
            case PYPI -> trimmed.toLowerCase(Locale.ROOT).replace('_', '-').replace('.', '-');
            case MAVEN -> trimmed;
        };
    }
}
