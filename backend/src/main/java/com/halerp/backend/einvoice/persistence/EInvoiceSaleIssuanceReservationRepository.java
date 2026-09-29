package com.halerp.backend.einvoice.persistence;

import com.halerp.backend.einvoice.domain.EInvoiceSaleIssuanceReservation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface EInvoiceSaleIssuanceReservationRepository
        extends JpaRepository<EInvoiceSaleIssuanceReservation, UUID> {
    Optional<EInvoiceSaleIssuanceReservation> findBySaleIdAndOrganizationIdAndReservationToken(
            UUID saleId, UUID organizationId, UUID reservationToken);
}
