package dev.sbomwatch.advisory.model;

/** Versions are a short run of letters, digits and separators. Anything else is refused at the door. */
public final class VersionPattern {

    public static final String REGEX = "^[0-9A-Za-z][0-9A-Za-z._+~-]{0,63}$";

    private VersionPattern() {
    }
}
