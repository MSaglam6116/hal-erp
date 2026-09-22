package com.halerp.backend.hks.domain;

import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.product.domain.Product;
import com.halerp.backend.user.domain.AppUser;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "inbound_shipment_lines")
public class InboundShipmentLine {
    private static final BigDecimal ZERO = new BigDecimal("0.000");
    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "organization_id", nullable = false) private Organization organization;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "account_id", nullable = false) private HksAccount account;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "draft_id", nullable = false) private InboundShipmentDraft draft;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "source_observation_id", nullable = false, updatable = false) private HksIncomingObservation sourceObservation;
    @Column(name = "line_key", nullable = false, length = 500, updatable = false) private String lineKey;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "product_id") private Product product;
    @Enumerated(EnumType.STRING) @Column(name = "product_resolution_status", nullable = false, length = 30) private InboundResolutionStatus productResolutionStatus;
    @Column(name = "external_kunye_no", length = 200, updatable = false) private String externalKunyeNo;
    @Column(name = "remote_product_id", length = 200, updatable = false) private String remoteProductId;
    @Column(name = "remote_variety_id", length = 200, updatable = false) private String remoteVarietyId;
    @Column(name = "remote_quantity_unit_id", length = 200, updatable = false) private String remoteQuantityUnitId;
    @Column(name = "declared_quantity", precision = 30, scale = 12, updatable = false) private BigDecimal declaredQuantity;
    @Column(name = "declared_unit", length = 100, updatable = false) private String declaredUnit;
    @Column(name = "measured_gross_weight", precision = 19, scale = 3) private BigDecimal measuredGrossWeight;
    @Column(name = "measured_tare_weight", precision = 19, scale = 3) private BigDecimal measuredTareWeight;
    @Column(name = "measured_net_weight", precision = 19, scale = 3) private BigDecimal measuredNetWeight;
    @Column(name = "accepted_quantity", precision = 19, scale = 3) private BigDecimal acceptedQuantity;
    @Column(name = "rejected_quantity", precision = 19, scale = 3) private BigDecimal rejectedQuantity;
    @Column(name = "missing_quantity", precision = 19, scale = 3) private BigDecimal missingQuantity;
    @Column(name = "excess_quantity", precision = 19, scale = 3) private BigDecimal excessQuantity;
    @Column(name = "discrepancy_quantity", precision = 19, scale = 3) private BigDecimal discrepancyQuantity;
    @Enumerated(EnumType.STRING) @Column(name = "discrepancy_reason", length = 40) private InboundDiscrepancyReason discrepancyReason;
    @Column(name = "verification_note", length = 500) private String verificationNote;
    @Enumerated(EnumType.STRING) @Column(name = "verification_status", nullable = false, length = 30) private InboundVerificationStatus verificationStatus;
    @Column(name = "verified_at") private Instant verifiedAt;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "verified_by_user_id") private AppUser verifiedBy;
    @Version @Column(nullable = false) private long version;

    protected InboundShipmentLine() {}

    public InboundShipmentLine(InboundShipmentDraft draft, HksIncomingObservation observation, String lineKey) {
        this.organization = draft.getOrganization();
        this.account = draft.getAccount();
        this.draft = draft;
        this.sourceObservation = observation;
        this.lineKey = lineKey;
        this.externalKunyeNo = observation.getExternalKunyeNo();
        this.remoteProductId = observation.getProductExternalId();
        this.remoteVarietyId = observation.getVarietyExternalId();
        this.remoteQuantityUnitId = observation.getQuantityUnitExternalId();
        this.declaredQuantity = observation.getDeclaredQuantity();
        this.declaredUnit = observation.getQuantityUnitName();
        this.productResolutionStatus = InboundResolutionStatus.UNMATCHED;
        this.verificationStatus = InboundVerificationStatus.PENDING;
    }

    public void resolveProduct(Product product, InboundResolutionStatus status) {
        this.product = product;
        this.productResolutionStatus = status;
    }

    public void verify(BigDecimal gross, BigDecimal tare, BigDecimal net, BigDecimal accepted,
            BigDecimal rejected, InboundDiscrepancyReason reason, String note, AppUser actor, Instant now) {
        if (declaredQuantity == null) throw new IllegalStateException("A declared quantity is required before physical verification");
        accepted = localQuantity(accepted, "Accepted quantity");
        rejected = rejected == null ? ZERO : localQuantity(rejected, "Rejected quantity");
        gross = optionalLocalQuantity(gross, "Gross weight");
        tare = optionalLocalQuantity(tare, "Tare weight");
        net = optionalLocalQuantity(net, "Net weight");
        if (gross != null && tare != null && gross.compareTo(tare) < 0) throw new IllegalArgumentException("Gross weight cannot be less than tare weight");
        if (net == null && gross != null && tare != null) net = gross.subtract(tare);
        BigDecimal declaredLocal = declaredQuantity.setScale(3, java.math.RoundingMode.UNNECESSARY);
        BigDecimal shortfall = declaredLocal.subtract(accepted).max(ZERO);
        BigDecimal excess = accepted.subtract(declaredLocal).max(ZERO);
        BigDecimal missing = shortfall.subtract(rejected).max(ZERO);
        BigDecimal discrepancy = declaredLocal.subtract(accepted).abs();
        if ((discrepancy.signum() != 0 || rejected.signum() != 0) && reason == null) {
            throw new IllegalArgumentException("A discrepancy reason is required");
        }
        this.measuredGrossWeight = gross;
        this.measuredTareWeight = tare;
        this.measuredNetWeight = net;
        this.acceptedQuantity = accepted;
        this.rejectedQuantity = rejected;
        this.missingQuantity = missing;
        this.excessQuantity = excess;
        this.discrepancyQuantity = discrepancy;
        this.discrepancyReason = reason;
        this.verificationNote = clean(note);
        this.verifiedBy = actor;
        this.verifiedAt = now;
        this.verificationStatus = InboundVerificationStatus.VERIFIED;
    }

    private static BigDecimal localQuantity(BigDecimal value, String label) {
        if (value == null || value.signum() < 0 || value.scale() > 3) throw new IllegalArgumentException(label + " must be non-negative with at most 3 decimals");
        return value.setScale(3);
    }
    private static BigDecimal optionalLocalQuantity(BigDecimal value, String label) { return value == null ? null : localQuantity(value, label); }
    private static String clean(String value) { return value == null || value.isBlank() ? null : value.trim(); }

    public UUID getId() { return id; }
    public InboundShipmentDraft getDraft() { return draft; }
    public HksIncomingObservation getSourceObservation() { return sourceObservation; }
    public String getLineKey() { return lineKey; }
    public Product getProduct() { return product; }
    public InboundResolutionStatus getProductResolutionStatus() { return productResolutionStatus; }
    public String getExternalKunyeNo() { return externalKunyeNo; }
    public String getRemoteProductId() { return remoteProductId; }
    public String getRemoteVarietyId() { return remoteVarietyId; }
    public String getRemoteQuantityUnitId() { return remoteQuantityUnitId; }
    public BigDecimal getDeclaredQuantity() { return declaredQuantity; }
    public String getDeclaredUnit() { return declaredUnit; }
    public BigDecimal getMeasuredGrossWeight() { return measuredGrossWeight; }
    public BigDecimal getMeasuredTareWeight() { return measuredTareWeight; }
    public BigDecimal getMeasuredNetWeight() { return measuredNetWeight; }
    public BigDecimal getAcceptedQuantity() { return acceptedQuantity; }
    public BigDecimal getRejectedQuantity() { return rejectedQuantity; }
    public BigDecimal getMissingQuantity() { return missingQuantity; }
    public BigDecimal getExcessQuantity() { return excessQuantity; }
    public BigDecimal getDiscrepancyQuantity() { return discrepancyQuantity; }
    public InboundDiscrepancyReason getDiscrepancyReason() { return discrepancyReason; }
    public String getVerificationNote() { return verificationNote; }
    public InboundVerificationStatus getVerificationStatus() { return verificationStatus; }
    public Instant getVerifiedAt() { return verifiedAt; }
    public AppUser getVerifiedBy() { return verifiedBy; }
    public long getVersion() { return version; }
}
