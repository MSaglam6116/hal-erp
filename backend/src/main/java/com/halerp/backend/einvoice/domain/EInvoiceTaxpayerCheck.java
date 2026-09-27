package com.halerp.backend.einvoice.domain;

import com.halerp.backend.organization.domain.Organization;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

/**
 * A cached CheckUser result for one VKN, so routing a Sale's invoice doesn't call Izibiz again for
 * every repeat customer. See {@code EInvoiceTaxpayerService} for the cache TTL and refresh policy.
 */
@Entity
@Table(name = "einvoice_taxpayer_checks")
public class EInvoiceTaxpayerCheck {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "organization_id", nullable = false)
    private Organization organization;
    @Column(nullable = false, length = 20) private String vkn;
    @Column(nullable = false) private boolean registered;
    @Column(name = "gib_alias", length = 200) private String gibAlias;
    @Column(name = "gib_title", length = 250) private String gibTitle;
    @Column(name = "checked_at", nullable = false) private Instant checkedAt;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Version @Column(nullable = false) private long version;

    protected EInvoiceTaxpayerCheck() {}
    public EInvoiceTaxpayerCheck(Organization organization, String vkn, boolean registered,
                                 String gibAlias, String gibTitle, Instant checkedAt) {
        this.organization = organization;
        this.vkn = requireVkn(vkn);
        applyResult(registered, gibAlias, gibTitle, checkedAt);
    }
    @PrePersist void onCreate() { Instant now = Instant.now(); createdAt = now; updatedAt = now; }
    @PreUpdate void onUpdate() { updatedAt = Instant.now(); }

    public void applyResult(boolean registered, String gibAlias, String gibTitle, Instant checkedAt) {
        this.registered = registered;
        this.gibAlias = registered ? requireNonBlank(gibAlias, "GİB alias") : null;
        this.gibTitle = registered ? gibTitle : null;
        this.checkedAt = checkedAt;
    }
    public boolean isStale(java.time.Duration ttl, Instant now) {
        return checkedAt == null || checkedAt.plus(ttl).isBefore(now);
    }
    private static String requireVkn(String vkn) {
        if (vkn == null || !vkn.matches("\\d{10,11}")) throw new IllegalArgumentException("A valid VKN/TCKN is required");
        return vkn;
    }
    private static String requireNonBlank(String value, String field) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException(field + " is required for a registered taxpayer");
        return value.trim();
    }
    public UUID getId() { return id; }
    public Organization getOrganization() { return organization; }
    public String getVkn() { return vkn; }
    public boolean isRegistered() { return registered; }
    public String getGibAlias() { return gibAlias; }
    public String getGibTitle() { return gibTitle; }
    public Instant getCheckedAt() { return checkedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
