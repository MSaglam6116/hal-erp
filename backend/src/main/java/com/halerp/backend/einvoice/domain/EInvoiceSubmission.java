package com.halerp.backend.einvoice.domain;

import com.halerp.backend.organization.domain.Organization;
import jakarta.persistence.*;
import com.halerp.backend.einvoice.api.dto.SaleInvoicePreviewResponse;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "einvoice_submissions")
public class EInvoiceSubmission {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "organization_id", nullable = false)
    private Organization organization;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "account_id", nullable = false)
    private EInvoiceAccount account;
    @Enumerated(EnumType.STRING) @Column(name = "document_type", nullable = false, length = 10)
    private EInvoiceDocumentType documentType;
    /** Sale this invoice was issued for; null for the standalone connectivity-test flow. */
    @Column(name = "sale_id") private UUID saleId;
    @Column(name = "invoice_number", nullable = false, length = 16) private String invoiceNumber;
    @Column(name = "invoice_uuid", nullable = false, length = 40) private String invoiceUuid;
    @Column(name = "receiver_vkn", nullable = false, length = 20) private String receiverVkn;
    /** GİB posta kutusu alias. Required for EFATURA; e-Arşiv has no such registration to target. */
    @Column(name = "receiver_alias", length = 200) private String receiverAlias;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private EInvoiceSubmissionStatus status;
    @Column(name = "gib_status_code", length = 10) private String gibStatusCode;
    @Column(name = "gib_status_description", length = 300) private String gibStatusDescription;
    /** e-Arşiv's WEB_KEY: needed later to fetch the archived document or let the customer view it. */
    @Column(name = "web_key", length = 200) private String webKey;
    @Column(name = "last_error_category", length = 60) private String lastErrorCategory;
    @Column(name = "last_error_message", length = 500) private String lastErrorMessage;
    @Column(name = "attempt_count", nullable = false) private int attemptCount;
    @Column(name = "sent_at") private Instant sentAt;
    @Column(name = "last_checked_at") private Instant lastCheckedAt;
    @Column(name = "cancellation_token") private UUID cancellationToken;
    @Column(name = "cancellation_reason", length = EInvoiceCancellationReason.MAX_LENGTH)
    private String cancellationReason;
    @Column(name = "cancellation_requested_at") private Instant cancellationRequestedAt;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Version @Column(nullable = false) private long version;
    @JdbcTypeCode(SqlTypes.JSON) @Column(name = "preview_intent", columnDefinition = "jsonb")
    private SaleInvoicePreviewResponse previewIntent;
    @JdbcTypeCode(SqlTypes.JSON) @Column(name = "issued_preview", columnDefinition = "jsonb")
    private SaleInvoicePreviewResponse issuedPreview;
    @Column(name = "preview_version") private Short previewVersion;

    protected EInvoiceSubmission() {}
    public EInvoiceSubmission(Organization organization, EInvoiceAccount account, EInvoiceDocumentType documentType,
                              UUID saleId, String invoiceNumber, String invoiceUuid, String receiverVkn,
                              String receiverAlias) {
        this.organization = organization;
        this.account = account;
        this.documentType = documentType;
        this.saleId = saleId;
        this.invoiceNumber = requireToken(invoiceNumber, "Invoice number");
        this.invoiceUuid = requireToken(invoiceUuid, "Invoice UUID");
        this.receiverVkn = requireToken(receiverVkn, "Receiver VKN");
        if (documentType == EInvoiceDocumentType.EFATURA) {
            this.receiverAlias = requireToken(receiverAlias, "Receiver alias");
        } else {
            this.receiverAlias = blankToNull(receiverAlias);
        }
        this.status = EInvoiceSubmissionStatus.PENDING;
        this.attemptCount = 0;
    }
    @PrePersist void onCreate() { Instant now = Instant.now(); createdAt = now; updatedAt = now; }
    @PreUpdate void onUpdate() { updatedAt = Instant.now(); }

    public void recordSendAttempt(boolean accepted, Instant now, String errorCategory, String errorMessage,
                                  String webKey) {
        if (status == EInvoiceSubmissionStatus.CANCELLATION_PENDING
                || status == EInvoiceSubmissionStatus.CANCELLED) {
            throw new IllegalStateException("A cancellation lifecycle cannot accept another send attempt");
        }
        attemptCount++;
        if (accepted) {
            // e-Fatura's acceptance only means it entered GİB's processing queue (confirmed later via
            // GetInvoiceStatus/1300). e-Arşiv has no such second, asynchronous confirmation step -
            // Izibiz's accepted WriteToArchiveExtended response is itself the final word.
            status = documentType == EInvoiceDocumentType.EARSIV
                    ? EInvoiceSubmissionStatus.SUCCESS : EInvoiceSubmissionStatus.PROCESSING;
            sentAt = now;
            this.webKey = webKey;
            lastErrorCategory = null;
            lastErrorMessage = null;
        } else {
            status = EInvoiceSubmissionStatus.RETRY_WAIT;
            lastErrorCategory = errorCategory;
            lastErrorMessage = errorMessage;
        }
        promoteAcceptedPreview();
    }
    public void recordStatus(Instant now, String statusCode, String statusDescription, String webKey) {
        this.lastCheckedAt = now;
        this.gibStatusCode = statusCode;
        this.gibStatusDescription = statusDescription;
        if (webKey != null) this.webKey = webKey;
        if (documentType == EInvoiceDocumentType.EFATURA) {
            this.status = deriveEfaturaStatus(statusCode, this.status);
        }
        promoteAcceptedPreview();
        if (status == EInvoiceSubmissionStatus.FAILED) previewIntent = null;
        // EARSIV: recordSendAttempt already set the final status; a later status query only refreshes
        // the descriptive fields above (Izibiz's e-Arşiv status text is not a documented, stable code
        // table the way GİB's e-Fatura codes are - see AGENTS.md docs/domain/REGULATORY_ASSUMPTIONS.md
        // once real e-Arşiv responses have been observed).
    }
    public void reserveCancellation(Instant now, String reason, UUID token) {
        if (documentType != EInvoiceDocumentType.EARSIV) {
            throw new IllegalStateException("Only an e-Arşiv submission can be cancelled through this flow");
        }
        if (status != EInvoiceSubmissionStatus.SUCCESS) {
            throw new IllegalStateException("Only a successfully archived e-Arşiv invoice can be cancelled");
        }
        if (invoiceNumber == null || invoiceNumber.isBlank() || invoiceUuid == null || invoiceUuid.isBlank()) {
            throw new IllegalStateException("The e-Arşiv submission is missing provider document identity");
        }
        if (token == null) throw new IllegalArgumentException("Cancellation token is required");
        this.cancellationReason = EInvoiceCancellationReason.normalize(reason);
        this.cancellationToken = token;
        this.cancellationRequestedAt = now;
        this.status = EInvoiceSubmissionStatus.CANCELLATION_PENDING;
        this.lastErrorCategory = null;
        this.lastErrorMessage = null;
    }
    public void completeCancellation(Instant now, UUID token) {
        requireCancellationOwner(token);
        this.status = EInvoiceSubmissionStatus.CANCELLED;
        this.lastCheckedAt = now;
        this.gibStatusDescription = cancellationReason;
        this.cancellationToken = null;
        this.lastErrorCategory = null;
        this.lastErrorMessage = null;
    }
    public void rejectCancellation(UUID token, String errorCategory, String errorMessage) {
        requireCancellationOwner(token);
        this.status = EInvoiceSubmissionStatus.SUCCESS;
        this.cancellationToken = null;
        this.cancellationReason = null;
        this.cancellationRequestedAt = null;
        this.lastErrorCategory = errorCategory;
        this.lastErrorMessage = errorMessage;
    }
    public void recordCancellationUncertain(Instant now, UUID token, String errorCategory, String errorMessage) {
        requireCancellationOwner(token);
        this.lastCheckedAt = now;
        this.lastErrorCategory = errorCategory;
        this.lastErrorMessage = errorMessage;
    }
    public void releaseCancellation(UUID token) {
        requireCancellationOwner(token);
        this.status = EInvoiceSubmissionStatus.SUCCESS;
        this.cancellationToken = null;
        this.cancellationReason = null;
        this.cancellationRequestedAt = null;
        this.lastErrorCategory = null;
        this.lastErrorMessage = null;
    }
    private void requireCancellationOwner(UUID token) {
        if (status != EInvoiceSubmissionStatus.CANCELLATION_PENDING
                || token == null || !token.equals(cancellationToken)) {
            throw new IllegalStateException("Cancellation reservation is not owned by this request");
        }
    }
    private static EInvoiceSubmissionStatus deriveEfaturaStatus(String gibStatusCode, EInvoiceSubmissionStatus current) {
        if (gibStatusCode == null || gibStatusCode.isBlank()) return current;
        return switch (gibStatusCode.trim()) {
            case "1300" -> EInvoiceSubmissionStatus.SUCCESS;
            case "1110", "1111", "1120", "1130", "1131", "1132", "1133", "1140", "1141", "1142", "1143",
                 "1150", "1160", "1161", "1162", "1163", "1170", "1171", "1172", "1175", "1176", "1177",
                 "1180", "1181", "1182", "1183", "1190", "1195", "1215" -> EInvoiceSubmissionStatus.FAILED;
            case "1210", "1220", "1230" -> EInvoiceSubmissionStatus.RETRY_WAIT;
            default -> EInvoiceSubmissionStatus.PROCESSING;
        };
    }
    private static String requireToken(String value, String field) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException(field + " is required");
        return value.trim();
    }
    private static String blankToNull(String value) { return value == null || value.isBlank() ? null : value.trim(); }
    public void capturePreviewIntent(SaleInvoicePreviewResponse preview) {
        if (status != EInvoiceSubmissionStatus.PENDING || previewIntent != null || issuedPreview != null) {
            throw new IllegalStateException("Invoice preview intent is already owned");
        }
        if (preview == null || !java.util.Objects.equals(saleId, preview.saleId())
                || !invoiceNumber.equals(preview.invoiceNumber()) || !invoiceUuid.equalsIgnoreCase(preview.ettn())) {
            throw new IllegalArgumentException("Invoice preview identity does not match the submission");
        }
        previewIntent = preview;
        previewVersion = 1;
    }
    private void promoteAcceptedPreview() {
        if (status == EInvoiceSubmissionStatus.SUCCESS && issuedPreview == null && previewIntent != null) {
            issuedPreview = previewIntent;
            previewIntent = null;
        }
        if (status == EInvoiceSubmissionStatus.SUCCESS && previewVersion != null && issuedPreview == null) {
            throw new IllegalStateException("Accepted invoice requires its owned preview");
        }
    }
    public SaleInvoicePreviewResponse getIssuedPreview() { return issuedPreview; }
    public SaleInvoicePreviewResponse getPreviewIntent() { return previewIntent; }
    public UUID getId() { return id; }
    public Organization getOrganization() { return organization; }
    public EInvoiceAccount getAccount() { return account; }
    public EInvoiceDocumentType getDocumentType() { return documentType; }
    public UUID getSaleId() { return saleId; }
    public String getInvoiceNumber() { return invoiceNumber; }
    public String getInvoiceUuid() { return invoiceUuid; }
    public String getReceiverVkn() { return receiverVkn; }
    public String getReceiverAlias() { return receiverAlias; }
    public EInvoiceSubmissionStatus getStatus() { return status; }
    public String getGibStatusCode() { return gibStatusCode; }
    public String getGibStatusDescription() { return gibStatusDescription; }
    public String getWebKey() { return webKey; }
    public String getLastErrorCategory() { return lastErrorCategory; }
    public String getLastErrorMessage() { return lastErrorMessage; }
    public int getAttemptCount() { return attemptCount; }
    public Instant getSentAt() { return sentAt; }
    public Instant getLastCheckedAt() { return lastCheckedAt; }
    public UUID getCancellationToken() { return cancellationToken; }
    public String getCancellationReason() { return cancellationReason; }
    public Instant getCancellationRequestedAt() { return cancellationRequestedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
