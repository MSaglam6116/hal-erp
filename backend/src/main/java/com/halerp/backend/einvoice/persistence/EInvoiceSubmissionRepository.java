package com.halerp.backend.einvoice.persistence;

import com.halerp.backend.einvoice.domain.EInvoiceSubmission;
import com.halerp.backend.einvoice.domain.EInvoiceSubmissionStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EInvoiceSubmissionRepository extends JpaRepository<EInvoiceSubmission, UUID> {
    Optional<EInvoiceSubmission> findByIdAndOrganizationId(UUID id, UUID organizationId);
    List<EInvoiceSubmission> findAllByOrganizationIdOrderByCreatedAtDesc(UUID organizationId);
    Optional<EInvoiceSubmission> findFirstByOrganizationIdAndSaleIdAndStatusNotInOrderByCreatedAtDesc(
            UUID organizationId, UUID saleId, List<EInvoiceSubmissionStatus> terminalStatuses);
    long countByOrganizationIdAndSaleIdAndStatusNotIn(
            UUID organizationId, UUID saleId, List<EInvoiceSubmissionStatus> terminalStatuses);
    boolean existsByOrganizationIdAndInvoiceNumber(UUID organizationId, String invoiceNumber);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select submission from EInvoiceSubmission submission where submission.id=:id and submission.organization.id=:organizationId")
    Optional<EInvoiceSubmission> findByIdForUpdate(@Param("id") UUID id, @Param("organizationId") UUID organizationId);
}
