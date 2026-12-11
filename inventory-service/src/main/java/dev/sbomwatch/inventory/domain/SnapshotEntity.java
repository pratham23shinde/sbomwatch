package dev.sbomwatch.inventory.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "snapshots")
public class SnapshotEntity {

    @Id
    @Column(length = 36)
    private String id;

    @Column(name = "service_id", nullable = false, length = 36)
    private String serviceId;

    @Column(name = "source_name", nullable = false, length = 120)
    private String sourceName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private SnapshotFormat format;

    @Column(name = "component_count", nullable = false)
    private int componentCount;

    @Column(name = "skipped_count", nullable = false)
    private int skippedCount;

    @Column(name = "ingested_at", nullable = false)
    private Instant ingestedAt;

    protected SnapshotEntity() {
    }

    public SnapshotEntity(String id, String serviceId, String sourceName, SnapshotFormat format,
                          int componentCount, int skippedCount, Instant ingestedAt) {
        this.id = id;
        this.serviceId = serviceId;
        this.sourceName = sourceName;
        this.format = format;
        this.componentCount = componentCount;
        this.skippedCount = skippedCount;
        this.ingestedAt = ingestedAt;
    }

    public String getId() { return id; }
    public String getServiceId() { return serviceId; }
    public String getSourceName() { return sourceName; }
    public SnapshotFormat getFormat() { return format; }
    public int getComponentCount() { return componentCount; }
    public int getSkippedCount() { return skippedCount; }
    public Instant getIngestedAt() { return ingestedAt; }
}
