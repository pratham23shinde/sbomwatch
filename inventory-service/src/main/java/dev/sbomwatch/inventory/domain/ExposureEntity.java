package dev.sbomwatch.inventory.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * One vulnerable package version that one service ships. The key is the service, the package,
 * the version and the advisory, not a component row, so a new snapshot that still ships the
 * same version keeps the same exposure, including any decision made about it.
 */
@Entity
@Table(name = "exposures")
public class ExposureEntity {

    @Id
    @Column(length = 36)
    private String id;

    @Column(name = "service_id", nullable = false, length = 36)
    private String serviceId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Ecosystem ecosystem;

    @Column(name = "package_name", nullable = false, length = 214)
    private String packageName;

    @Column(nullable = false, length = 64)
    private String version;

    @Column(name = "advisory_id", nullable = false, length = 32)
    private String advisoryId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Severity severity;

    @Column(name = "fixed_version", length = 64)
    private String fixedVersion;

    @Column(nullable = false, length = 500)
    private String summary;

    @Column(name = "reference_url", nullable = false, length = 300)
    private String referenceUrl;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private ExposureStatus status;

    @Column(name = "detected_at", nullable = false)
    private Instant detectedAt;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    @Column(name = "decided_by", length = 60)
    private String decidedBy;

    @Column(name = "decision_note", length = 280)
    private String decisionNote;

    @Column(name = "decided_at")
    private Instant decidedAt;

    protected ExposureEntity() {
    }

    public ExposureEntity(String id, String serviceId, Ecosystem ecosystem, String packageName, String version,
                          String advisoryId, Severity severity, String fixedVersion, String summary,
                          String referenceUrl, Instant detectedAt) {
        this.id = id;
        this.serviceId = serviceId;
        this.ecosystem = ecosystem;
        this.packageName = packageName;
        this.version = version;
        this.advisoryId = advisoryId;
        this.severity = severity;
        this.fixedVersion = fixedVersion;
        this.summary = summary;
        this.referenceUrl = referenceUrl;
        this.status = ExposureStatus.OPEN;
        this.detectedAt = detectedAt;
    }

    public void refreshDetails(Severity severity, String fixedVersion, String summary, String referenceUrl) {
        this.severity = severity;
        this.fixedVersion = fixedVersion;
        this.summary = summary;
        this.referenceUrl = referenceUrl;
    }

    public void reopen(Instant at) {
        this.status = ExposureStatus.OPEN;
        this.detectedAt = at;
        this.resolvedAt = null;
        this.decidedBy = null;
        this.decisionNote = null;
        this.decidedAt = null;
    }

    public void acknowledge(String by, String note, Instant at) {
        this.status = ExposureStatus.ACKNOWLEDGED;
        this.decidedBy = by;
        this.decisionNote = note;
        this.decidedAt = at;
    }

    public void undoAcknowledgement(Instant at) {
        // Undoes an acknowledgement; the exposure is open again and the decision is cleared.
        this.status = ExposureStatus.OPEN;
        this.decidedBy = null;
        this.decisionNote = null;
        this.decidedAt = at;
    }

    public void resolve(Instant at) {
        this.status = ExposureStatus.RESOLVED;
        this.resolvedAt = at;
    }

    public String getId() { return id; }
    public String getServiceId() { return serviceId; }
    public Ecosystem getEcosystem() { return ecosystem; }
    public String getPackageName() { return packageName; }
    public String getVersion() { return version; }
    public String getAdvisoryId() { return advisoryId; }
    public Severity getSeverity() { return severity; }
    public String getFixedVersion() { return fixedVersion; }
    public String getSummary() { return summary; }
    public String getReferenceUrl() { return referenceUrl; }
    public ExposureStatus getStatus() { return status; }
    public Instant getDetectedAt() { return detectedAt; }
    public Instant getResolvedAt() { return resolvedAt; }
    public String getDecidedBy() { return decidedBy; }
    public String getDecisionNote() { return decisionNote; }
    public Instant getDecidedAt() { return decidedAt; }
}
