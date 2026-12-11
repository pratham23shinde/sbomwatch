package dev.sbomwatch.inventory.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "services")
public class ServiceEntity {

    @Id
    @Column(length = 36)
    private String id;

    @Column(nullable = false, unique = true, length = 60)
    private String name;

    @Column(nullable = false, length = 80)
    private String owner;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Tier tier;

    @Column(name = "active_snapshot_id", length = 36)
    private String activeSnapshotId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected ServiceEntity() {
    }

    public ServiceEntity(String id, String name, String owner, Tier tier, Instant createdAt) {
        this.id = id;
        this.name = name;
        this.owner = owner;
        this.tier = tier;
        this.createdAt = createdAt;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public String getOwner() { return owner; }
    public Tier getTier() { return tier; }
    public String getActiveSnapshotId() { return activeSnapshotId; }
    public void setActiveSnapshotId(String activeSnapshotId) { this.activeSnapshotId = activeSnapshotId; }
    public Instant getCreatedAt() { return createdAt; }
}
