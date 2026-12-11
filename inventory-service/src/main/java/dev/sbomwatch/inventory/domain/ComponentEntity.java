package dev.sbomwatch.inventory.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "components")
public class ComponentEntity {

    @Id
    @Column(length = 36)
    private String id;

    @Column(name = "snapshot_id", nullable = false, length = 36)
    private String snapshotId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Ecosystem ecosystem;

    @Column(nullable = false, length = 214)
    private String name;

    @Column(nullable = false, length = 64)
    private String version;

    @Column(nullable = false, length = 300)
    private String purl;

    protected ComponentEntity() {
    }

    public ComponentEntity(String id, String snapshotId, Ecosystem ecosystem, String name, String version, String purl) {
        this.id = id;
        this.snapshotId = snapshotId;
        this.ecosystem = ecosystem;
        this.name = name;
        this.version = version;
        this.purl = purl;
    }

    public String getId() { return id; }
    public String getSnapshotId() { return snapshotId; }
    public Ecosystem getEcosystem() { return ecosystem; }
    public String getName() { return name; }
    public String getVersion() { return version; }
    public String getPurl() { return purl; }
}
