package dev.sbomwatch.inventory.domain;

import java.util.Locale;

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

    public static Ecosystem fromPurlType(String type) {
        for (Ecosystem e : values()) {
            if (e.purlType.equals(type.toLowerCase(Locale.ROOT))) {
                return e;
            }
        }
        return null;
    }

    /** Same canonical form the advisory service uses, so names compare equal across the two services. */
    public String normalizeName(String name) {
        String trimmed = name.trim();
        return switch (this) {
            case NPM -> trimmed.toLowerCase(Locale.ROOT);
            case PYPI -> trimmed.toLowerCase(Locale.ROOT).replace('_', '-').replace('.', '-');
            case MAVEN -> trimmed;
        };
    }
}
