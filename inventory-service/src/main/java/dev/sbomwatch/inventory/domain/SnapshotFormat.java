package dev.sbomwatch.inventory.domain;

public enum SnapshotFormat {
    NPM_LOCKFILE("package-lock.json"),
    MAVEN_POM("pom.xml"),
    PYPI_REQUIREMENTS("requirements.txt"),
    CYCLONEDX_JSON("CycloneDX JSON SBOM");

    private final String label;

    SnapshotFormat(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
