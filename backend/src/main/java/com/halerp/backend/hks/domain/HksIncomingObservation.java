package com.halerp.backend.hks.domain;

import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.user.domain.AppUser;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Immutable normalized evidence returned by an HKS read operation. */
@Entity
@Table(name = "hks_incoming_observations")
public class HksIncomingObservation {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "organization_id", nullable = false, updatable = false)
    private Organization organization;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "account_id", nullable = false, updatable = false)
    private HksAccount account;
    @Column(name = "source_operation", nullable = false, length = 120, updatable = false) private String sourceOperation;
    @Column(name = "correlation_key", nullable = false, length = 600, updatable = false) private String correlationKey;
    @Column(name = "content_hash", nullable = false, length = 64, updatable = false) private String contentHash;
    @Column(name = "observation_sequence", nullable = false, updatable = false) private int observationSequence;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "supersedes_observation_id", updatable = false)
    private HksIncomingObservation supersedes;
    @Column(name = "remote_unique_id", length = 500, updatable = false) private String remoteUniqueId;
    @Column(name = "external_kunye_no", length = 200, updatable = false) private String externalKunyeNo;
    @Column(name = "notification_date_raw", length = 100, updatable = false) private String notificationDateRaw;
    @Column(name = "vehicle_plate", length = 100, updatable = false) private String vehiclePlate;
    @Column(name = "document_number", length = 250, updatable = false) private String documentNumber;
    @Column(name = "document_type_external_id", length = 200, updatable = false) private String documentTypeExternalId;
    @Column(name = "sender_identifier", length = 100, updatable = false) private String senderIdentifier;
    @Column(name = "sender_name", length = 500, updatable = false) private String senderName;
    @Column(name = "producer_identifier", length = 100, updatable = false) private String producerIdentifier;
    @Column(name = "producer_name", length = 500, updatable = false) private String producerName;
    @Column(name = "owner_identifier", length = 100, updatable = false) private String ownerIdentifier;
    @Column(name = "owner_name", length = 500, updatable = false) private String ownerName;
    @Column(name = "destination_workplace_external_id", length = 200, updatable = false) private String destinationWorkplaceExternalId;
    @Column(name = "product_external_id", length = 200, updatable = false) private String productExternalId;
    @Column(name = "variety_external_id", length = 200, updatable = false) private String varietyExternalId;
    @Column(name = "product_name", length = 500, updatable = false) private String productName;
    @Column(name = "variety_name", length = 500, updatable = false) private String varietyName;
    @Column(name = "quantity_unit_external_id", length = 200, updatable = false) private String quantityUnitExternalId;
    @Column(name = "quantity_unit_name", length = 100, updatable = false) private String quantityUnitName;
    @Column(name = "production_method_external_id", length = 200, updatable = false) private String productionMethodExternalId;
    @Column(name = "production_method_name", length = 500, updatable = false) private String productionMethodName;
    @Column(name = "production_place", length = 500, updatable = false) private String productionPlace;
    @Column(name = "production_date_raw", length = 100, updatable = false) private String productionDateRaw;
    @Column(name = "route_from", length = 500, updatable = false) private String routeFrom;
    @Column(name = "route_to", length = 500, updatable = false) private String routeTo;
    @Column(name = "declared_quantity", precision = 30, scale = 12, updatable = false) private BigDecimal declaredQuantity;
    @Column(name = "remaining_quantity", precision = 30, scale = 12, updatable = false) private BigDecimal remainingQuantity;
    @Column(name = "remote_purchase_price", precision = 30, scale = 8, updatable = false) private BigDecimal remotePurchasePrice;
    @Column(name = "observed_at", nullable = false, updatable = false) private Instant observedAt;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "imported_by_user_id", nullable = false, updatable = false)
    private AppUser importedBy;

    protected HksIncomingObservation() {}

    public HksIncomingObservation(Organization organization, HksAccount account, String sourceOperation,
            String correlationKey, String contentHash, int observationSequence, HksIncomingObservation supersedes,
            RemoteFacts facts, Instant observedAt, AppUser importedBy) {
        if (!organization.getId().equals(account.getOrganization().getId())) throw new IllegalArgumentException("HKS observation tenant mismatch");
        this.organization = organization;
        this.account = account;
        this.sourceOperation = required(sourceOperation);
        this.correlationKey = required(correlationKey);
        this.contentHash = required(contentHash);
        this.observationSequence = observationSequence;
        this.supersedes = supersedes;
        this.remoteUniqueId = clean(facts.remoteUniqueId());
        this.externalKunyeNo = clean(facts.externalKunyeNo());
        this.notificationDateRaw = clean(facts.notificationDateRaw());
        this.vehiclePlate = clean(facts.vehiclePlate());
        this.documentNumber = clean(facts.documentNumber());
        this.documentTypeExternalId = clean(facts.documentTypeExternalId());
        this.senderIdentifier = clean(facts.senderIdentifier());
        this.senderName = clean(facts.senderName());
        this.producerIdentifier = clean(facts.producerIdentifier());
        this.producerName = clean(facts.producerName());
        this.ownerIdentifier = clean(facts.ownerIdentifier());
        this.ownerName = clean(facts.ownerName());
        this.destinationWorkplaceExternalId = clean(facts.destinationWorkplaceExternalId());
        this.productExternalId = clean(facts.productExternalId());
        this.varietyExternalId = clean(facts.varietyExternalId());
        this.productName = clean(facts.productName());
        this.varietyName = clean(facts.varietyName());
        this.quantityUnitExternalId = clean(facts.quantityUnitExternalId());
        this.quantityUnitName = clean(facts.quantityUnitName());
        this.productionMethodExternalId = clean(facts.productionMethodExternalId());
        this.productionMethodName = clean(facts.productionMethodName());
        this.productionPlace = clean(facts.productionPlace());
        this.productionDateRaw = clean(facts.productionDateRaw());
        this.routeFrom = clean(facts.routeFrom());
        this.routeTo = clean(facts.routeTo());
        this.declaredQuantity = nonNegative(facts.declaredQuantity());
        this.remainingQuantity = nonNegative(facts.remainingQuantity());
        this.remotePurchasePrice = nonNegative(facts.remotePurchasePrice());
        this.observedAt = observedAt;
        this.importedBy = importedBy;
    }

    public record RemoteFacts(String remoteUniqueId, String externalKunyeNo, String notificationDateRaw,
            String vehiclePlate, String documentNumber, String documentTypeExternalId,
            String senderIdentifier, String senderName, String producerIdentifier, String producerName,
            String ownerIdentifier, String ownerName, String destinationWorkplaceExternalId,
            String productExternalId, String varietyExternalId, String productName, String varietyName,
            String quantityUnitExternalId, String quantityUnitName, String productionMethodExternalId,
            String productionMethodName, String productionPlace, String productionDateRaw,
            String routeFrom, String routeTo, BigDecimal declaredQuantity, BigDecimal remainingQuantity,
            BigDecimal remotePurchasePrice) {}

    private static String required(String value) { if (value == null || value.isBlank()) throw new IllegalArgumentException("Observation identity is required"); return value.trim(); }
    private static String clean(String value) { return value == null || value.isBlank() ? null : value.trim(); }
    private static BigDecimal nonNegative(BigDecimal value) { if (value != null && value.signum() < 0) throw new IllegalArgumentException("Remote quantity cannot be negative"); return value; }

    public UUID getId() { return id; }
    public Organization getOrganization() { return organization; }
    public HksAccount getAccount() { return account; }
    public String getSourceOperation() { return sourceOperation; }
    public String getCorrelationKey() { return correlationKey; }
    public String getContentHash() { return contentHash; }
    public int getObservationSequence() { return observationSequence; }
    public HksIncomingObservation getSupersedes() { return supersedes; }
    public String getRemoteUniqueId() { return remoteUniqueId; }
    public String getExternalKunyeNo() { return externalKunyeNo; }
    public String getNotificationDateRaw() { return notificationDateRaw; }
    public String getVehiclePlate() { return vehiclePlate; }
    public String getDocumentNumber() { return documentNumber; }
    public String getDocumentTypeExternalId() { return documentTypeExternalId; }
    public String getSenderIdentifier() { return senderIdentifier; }
    public String getSenderName() { return senderName; }
    public String getProducerIdentifier() { return producerIdentifier; }
    public String getProducerName() { return producerName; }
    public String getOwnerIdentifier() { return ownerIdentifier; }
    public String getOwnerName() { return ownerName; }
    public String getDestinationWorkplaceExternalId() { return destinationWorkplaceExternalId; }
    public String getProductExternalId() { return productExternalId; }
    public String getVarietyExternalId() { return varietyExternalId; }
    public String getProductName() { return productName; }
    public String getVarietyName() { return varietyName; }
    public String getQuantityUnitExternalId() { return quantityUnitExternalId; }
    public String getQuantityUnitName() { return quantityUnitName; }
    public String getProductionMethodExternalId() { return productionMethodExternalId; }
    public String getProductionMethodName() { return productionMethodName; }
    public String getProductionPlace() { return productionPlace; }
    public String getProductionDateRaw() { return productionDateRaw; }
    public String getRouteFrom() { return routeFrom; }
    public String getRouteTo() { return routeTo; }
    public BigDecimal getDeclaredQuantity() { return declaredQuantity; }
    public BigDecimal getRemainingQuantity() { return remainingQuantity; }
    public BigDecimal getRemotePurchasePrice() { return remotePurchasePrice; }
    public Instant getObservedAt() { return observedAt; }
    public AppUser getImportedBy() { return importedBy; }
}
