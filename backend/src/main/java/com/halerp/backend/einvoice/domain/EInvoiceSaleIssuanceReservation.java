package com.halerp.backend.einvoice.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/** Durable, fail-closed ownership of the pre-provider phase of one Sale issuance lifecycle. */
@Entity
@Table(name = "einvoice_sale_issuance_reservations")
public class EInvoiceSaleIssuanceReservation {
    @Id @Column(name = "sale_id", nullable = false) private UUID saleId;
    @Column(name = "organization_id", nullable = false) private UUID organizationId;
    @Column(name = "reservation_token", nullable = false, unique = true) private UUID reservationToken;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;

    protected EInvoiceSaleIssuanceReservation() {}

    public EInvoiceSaleIssuanceReservation(UUID saleId, UUID organizationId, UUID reservationToken) {
        this.saleId = saleId;
        this.organizationId = organizationId;
        this.reservationToken = reservationToken;
    }

    @PrePersist void onCreate() { createdAt = Instant.now(); }

    public UUID getSaleId() { return saleId; }
    public UUID getOrganizationId() { return organizationId; }
    public UUID getReservationToken() { return reservationToken; }
    public Instant getCreatedAt() { return createdAt; }
}
