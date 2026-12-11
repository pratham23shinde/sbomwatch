package dev.sbomwatch.inventory.parse;

import java.util.regex.Pattern;

/** The shapes of names and versions we accept. Anything else is skipped and counted, never stored. */
public final class Limits {

    public static final int MAX_NAME = 214;
    public static final int MAX_VERSION = 64;
    private static final Pattern VERSION = Pattern.compile("^[0-9A-Za-z][0-9A-Za-z._+~-]{0,63}$");
    private static final Pattern NPM_NAME = Pattern.compile("^(@[A-Za-z0-9._~-]+/)?[A-Za-z0-9._~-]+$");
    private static final Pattern MAVEN_NAME = Pattern.compile("^[A-Za-z0-9._-]+:[A-Za-z0-9._-]+$");
    private static final Pattern PYPI_NAME = Pattern.compile("^[A-Za-z0-9][A-Za-z0-9._-]*$");

    private Limits() {
    }

    public static boolean validVersion(String version) {
        return version != null && VERSION.matcher(version).matches();
    }

    public static boolean validNpmName(String name) {
        return name != null && name.length() <= MAX_NAME && NPM_NAME.matcher(name).matches();
    }

    public static boolean validMavenName(String name) {
        return name != null && name.length() <= MAX_NAME && MAVEN_NAME.matcher(name).matches();
    }

    public static boolean validPypiName(String name) {
        return name != null && name.length() <= MAX_NAME && PYPI_NAME.matcher(name).matches();
    }
}
