package com.halerp.backend.einvoice.domain;

import com.halerp.backend.organization.domain.Organization;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "einvoice_accounts")
public class EInvoiceAccount {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "organization_id", nullable = false)
    private Organization organization;
    @Column(nullable = false, length = 150) private String label;
    @Column(name = "environment_profile", length = 80) private String environmentProfile;
    @Column(name = "sender_vkn", nullable = false, length = 20) private String senderVkn;
    @Column(name = "sender_alias", nullable = false, length = 200) private String senderAlias;
    @Column(nullable = false) private boolean enabled;
    @Enumerated(EnumType.STRING) @Column(name = "health_status", nullable = false, length = 30)
    private EInvoiceAccountHealthStatus healthStatus;
    @Column(name = "last_health_check_at") private Instant lastHealthCheckAt;
    @Column(name = "last_health_error_category", length = 60) private String lastHealthErrorCategory;
    @Column(name = "last_health_error_code", length = 100) private String lastHealthErrorCode;
    @Column(name = "last_health_latency_ms") private Long lastHealthLatencyMs;
    @Column(name = "credential_ciphertext", nullable = false) private byte[] credentialCiphertext;
    @Column(name = "credential_nonce", nullable = false) private byte[] credentialNonce;
    @Column(name = "credential_format_version", nullable = false) private short credentialFormatVersion;
    @Column(name = "credential_key_version", nullable = false) private int credentialKeyVersion;
    @Column(name = "credential_version", nullable = false) private long credentialVersion;
    @Column(name = "credentials_updated_at", nullable = false) private Instant credentialsUpdatedAt;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Version @Column(nullable = false) private long version;

    protected EInvoiceAccount() {}
    public EInvoiceAccount(Organization organization, String label, String environmentProfile,
                            String senderVkn, String senderAlias,
                            EncryptedEInvoiceCredentials credentials, Instant now) {
        this.organization = organization;
        this.label = requireLabel(label);
        this.environmentProfile = trimToNull(environmentProfile);
        this.senderVkn = requireToken(senderVkn, "Sender VKN");
        this.senderAlias = requireToken(senderAlias, "Sender alias");
        this.enabled = false;
        this.healthStatus = EInvoiceAccountHealthStatus.NOT_CHECKED;
        setEncrypted(credentials);
        this.credentialVersion = 1;
        this.credentialsUpdatedAt = now;
    }
    @PrePersist void onCreate() { Instant now = Instant.now(); createdAt = now; updatedAt = now; }
    @PreUpdate void onUpdate() { updatedAt = Instant.now(); }
    public void updateMetadata(String label, String environmentProfile, String senderVkn, String senderAlias) {
        if ("DEMO".equals(this.environmentProfile) != "DEMO".equals(trimToNull(environmentProfile))) {
            throw new IllegalArgumentException("Mock ve gerçek sağlayıcı hesapları birbirine dönüştürülemez.");
        }
        this.label = requireLabel(label);
        this.environmentProfile = trimToNull(environmentProfile);
        this.senderVkn = requireToken(senderVkn, "Sender VKN");
        this.senderAlias = requireToken(senderAlias, "Sender alias");
    }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public void recordHealth(boolean healthy, Instant now, Long latencyMs, String errorCategory, String errorCode) {
        this.healthStatus = healthy ? EInvoiceAccountHealthStatus.HEALTHY : EInvoiceAccountHealthStatus.UNHEALTHY;
        this.lastHealthCheckAt = now;
        this.lastHealthLatencyMs = latencyMs;
        this.lastHealthErrorCategory = healthy ? null : trimToNull(errorCategory);
        this.lastHealthErrorCode = healthy ? null : trimToNull(errorCode);
    }
    public void rotateCredentials(EncryptedEInvoiceCredentials credentials, Instant now) {
        setEncrypted(credentials);
        credentialVersion++;
        credentialsUpdatedAt = now;
        healthStatus = EInvoiceAccountHealthStatus.NOT_CHECKED;
        lastHealthCheckAt = null;
        lastHealthErrorCategory = null;
        lastHealthErrorCode = null;
        lastHealthLatencyMs = null;
    }
    public EncryptedEInvoiceCredentials encryptedCredentials() {
        return new EncryptedEInvoiceCredentials(credentialCiphertext, credentialNonce,
                credentialFormatVersion, credentialKeyVersion);
    }
    private void setEncrypted(EncryptedEInvoiceCredentials credentials) {
        this.credentialCiphertext = credentials.ciphertext();
        this.credentialNonce = credentials.nonce();
        this.credentialFormatVersion = credentials.formatVersion();
        this.credentialKeyVersion = credentials.keyVersion();
    }
    private static String requireLabel(String label) {
        if (label == null || label.isBlank()) throw new IllegalArgumentException("E-Invoice account label is required");
        return label.trim();
    }
    private static String requireToken(String value, String field) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException(field + " is required");
        return value.trim();
    }
    private static String trimToNull(String value) { return value == null || value.isBlank() ? null : value.trim(); }
    public UUID getId() { return id; }
    public Organization getOrganization() { return organization; }
    public String getLabel() { return label; }
    public String getEnvironmentProfile() { return environmentProfile; }
    public String getSenderVkn() { return senderVkn; }
    public String getSenderAlias() { return senderAlias; }
    public boolean isEnabled() { return enabled; }
    public EInvoiceAccountHealthStatus getHealthStatus() { return healthStatus; }
    public Instant getLastHealthCheckAt() { return lastHealthCheckAt; }
    public String getLastHealthErrorCategory() { return lastHealthErrorCategory; }
    public String getLastHealthErrorCode() { return lastHealthErrorCode; }
    public Long getLastHealthLatencyMs() { return lastHealthLatencyMs; }
    public int getCredentialKeyVersion() { return credentialKeyVersion; }
    public long getCredentialVersion() { return credentialVersion; }
    public Instant getCredentialsUpdatedAt() { return credentialsUpdatedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
