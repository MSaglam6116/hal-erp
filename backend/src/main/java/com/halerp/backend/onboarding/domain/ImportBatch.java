package com.halerp.backend.onboarding.domain;

import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.user.domain.AppUser;
import jakarta.persistence.*;

import java.time.*;
import java.util.UUID;

@Entity
@Table(name = "import_batches")
public class ImportBatch {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "organization_id")
    private Organization organization;
    @Enumerated(EnumType.STRING) @Column(name = "import_type", nullable = false, length = 40)
    private ImportType importType;
    @Column(name = "original_filename", nullable = false, length = 255) private String originalFilename;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private ImportBatchStatus status;
    @Column(name = "adoption_date") private LocalDate adoptionDate;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "created_by_user_id")
    private AppUser createdBy;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "validated_at") private Instant validatedAt;
    @Column(name = "completed_at") private Instant completedAt;
    @Column(name = "total_row_count", nullable = false) private int totalRowCount;
    @Column(name = "valid_row_count", nullable = false) private int validRowCount;
    @Column(name = "invalid_row_count", nullable = false) private int invalidRowCount;
    @Column(name = "imported_row_count", nullable = false) private int importedRowCount;
    @Column(name = "skipped_row_count", nullable = false) private int skippedRowCount;
    @Column(name = "failure_message", length = 500) private String failureMessage;

    protected ImportBatch() {}
    public ImportBatch(Organization organization, ImportType type, String filename,
                       LocalDate adoptionDate, AppUser createdBy) {
        this.organization = organization; this.importType = type; this.originalFilename = filename;
        this.adoptionDate = adoptionDate; this.createdBy = createdBy; this.status = ImportBatchStatus.UPLOADED;
    }
    @PrePersist void createTime() { createdAt = Instant.now(); }
    public void validated(int total, int valid, int invalid) {
        require(ImportBatchStatus.UPLOADED, ImportBatchStatus.VALIDATED);
        totalRowCount = total; validRowCount = valid; invalidRowCount = invalid;
        validatedAt = Instant.now(); status = invalid == 0 ? ImportBatchStatus.READY : ImportBatchStatus.VALIDATED;
    }
    public void recount(int valid, int invalid) {
        if (status != ImportBatchStatus.VALIDATED && status != ImportBatchStatus.READY)
            throw new IllegalStateException("Batch decisions can no longer change");
        validRowCount = valid; invalidRowCount = invalid;
        status = invalid == 0 ? ImportBatchStatus.READY : ImportBatchStatus.VALIDATED;
    }
    public void beginImport() {
        if (status == ImportBatchStatus.IMPORTING) return;
        if (status != ImportBatchStatus.READY && status != ImportBatchStatus.FAILED)
            throw new IllegalStateException("Batch is not ready for import");
        status = ImportBatchStatus.IMPORTING; failureMessage = null;
    }
    public void progress(int imported, int skipped) {
        if (status != ImportBatchStatus.IMPORTING && status != ImportBatchStatus.FAILED)
            throw new IllegalStateException("Batch progress cannot be changed in its current state");
        if (imported < 0 || skipped < 0 || imported + skipped > totalRowCount)
            throw new IllegalArgumentException("Invalid import progress");
        importedRowCount = imported; skippedRowCount = skipped;
    }
    public void complete(int imported, int skipped) {
        require(ImportBatchStatus.IMPORTING); progress(imported, skipped);
        status = ImportBatchStatus.COMPLETED; completedAt = Instant.now(); failureMessage = null;
    }
    public void fail(String message, int imported, int skipped) {
        if (status != ImportBatchStatus.IMPORTING) throw new IllegalStateException("Batch is not importing");
        progress(imported, skipped);
        status = ImportBatchStatus.FAILED;
        failureMessage = message == null ? "İçe aktarma tamamlanamadı." : message.substring(0, Math.min(500, message.length()));
    }
    public void cancel() {
        if (status == ImportBatchStatus.IMPORTING || status == ImportBatchStatus.COMPLETED)
            throw new IllegalStateException("Importing or completed batch cannot be cancelled");
        status = ImportBatchStatus.CANCELLED;
    }
    private void require(ImportBatchStatus... allowed) {
        for (ImportBatchStatus value : allowed) if (status == value) return;
        throw new IllegalStateException("Invalid batch lifecycle transition");
    }
    public UUID getId() { return id; }
    public Organization getOrganization() { return organization; }
    public ImportType getImportType() { return importType; }
    public String getOriginalFilename() { return originalFilename; }
    public ImportBatchStatus getStatus() { return status; }
    public LocalDate getAdoptionDate() { return adoptionDate; }
    public AppUser getCreatedBy() { return createdBy; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getValidatedAt() { return validatedAt; }
    public Instant getCompletedAt() { return completedAt; }
    public int getTotalRowCount() { return totalRowCount; }
    public int getValidRowCount() { return validRowCount; }
    public int getInvalidRowCount() { return invalidRowCount; }
    public int getImportedRowCount() { return importedRowCount; }
    public int getSkippedRowCount() { return skippedRowCount; }
    public String getFailureMessage() { return failureMessage; }
}
