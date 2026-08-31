package com.halerp.backend.onboarding.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.*;

@Entity
@Table(name = "import_rows", uniqueConstraints = @UniqueConstraint(
        name = "uk_import_rows_batch_number", columnNames = {"batch_id", "row_number"}))
public class ImportRow {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "batch_id") private ImportBatch batch;
    @Column(name = "row_number", nullable = false) private int rowNumber;
    @JdbcTypeCode(SqlTypes.JSON) @Column(name = "normalized_data", nullable = false, columnDefinition = "jsonb")
    private Map<String, String> normalizedData;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 30) private ImportRowResult result;
    @Enumerated(EnumType.STRING) @Column(length = 20) private ImportDecision decision;
    @Column(name = "matched_entity_id") private UUID matchedEntityId;
    @Column(name = "imported_entity_id") private UUID importedEntityId;
    @Column(length = 500) private String message;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "imported_at") private Instant importedAt;

    protected ImportRow() {}
    public ImportRow(ImportBatch batch, int rowNumber, Map<String, String> data,
                     ImportRowResult result, ImportDecision decision, UUID matchedEntityId, String message) {
        this.batch = batch; this.rowNumber = rowNumber; this.normalizedData = Map.copyOf(data);
        this.result = result; this.decision = decision; this.matchedEntityId = matchedEntityId;
        this.message = bounded(message);
    }
    @PrePersist void createTime() { createdAt = Instant.now(); }
    public void decide(ImportDecision value, UUID matchedId) {
        if (batch.getStatus() != ImportBatchStatus.VALIDATED && batch.getStatus() != ImportBatchStatus.READY)
            throw new IllegalStateException("Row decisions can no longer change");
        if (result != ImportRowResult.DUPLICATE && result != ImportRowResult.MATCHED_EXISTING)
            throw new IllegalStateException("Only duplicate/matched rows accept decisions");
        if (value == ImportDecision.MATCH_EXISTING && matchedId == null)
            throw new IllegalArgumentException("Matched entity is required");
        decision = value; matchedEntityId = matchedId;
        result = value == ImportDecision.MATCH_EXISTING ? ImportRowResult.MATCHED_EXISTING
                : value == ImportDecision.SKIP ? ImportRowResult.SKIPPED : ImportRowResult.VALID;
        message = null;
    }
    public void imported(UUID entityId) { result = ImportRowResult.IMPORTED; importedEntityId = entityId; importedAt = Instant.now(); }
    public void matched(UUID entityId) { result = ImportRowResult.MATCHED_EXISTING; importedEntityId = entityId; importedAt = Instant.now(); }
    public void skipped(UUID entityId) { result = ImportRowResult.SKIPPED; importedEntityId = entityId; importedAt = Instant.now(); }
    public void failed(String failure) { result = ImportRowResult.FAILED; message = bounded(failure); }
    private static String bounded(String value) { return value == null ? null : value.substring(0, Math.min(500, value.length())); }
    public UUID getId() { return id; }
    public ImportBatch getBatch() { return batch; }
    public int getRowNumber() { return rowNumber; }
    public Map<String, String> getNormalizedData() { return Collections.unmodifiableMap(normalizedData); }
    public ImportRowResult getResult() { return result; }
    public ImportDecision getDecision() { return decision; }
    public UUID getMatchedEntityId() { return matchedEntityId; }
    public UUID getImportedEntityId() { return importedEntityId; }
    public String getMessage() { return message; }
    public Instant getImportedAt() { return importedAt; }
}
