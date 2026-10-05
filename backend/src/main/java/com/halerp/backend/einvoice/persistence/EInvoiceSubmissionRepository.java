package com.halerp.backend.einvoice.persistence;

import com.halerp.backend.einvoice.domain.EInvoiceSubmission;
import com.halerp.backend.einvoice.domain.EInvoiceSubmissionStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EInvoiceSubmissionRepository extends JpaRepository<EInvoiceSubmission, UUID> {
    interface SubmissionSaleIdentity {
        UUID getId();
        UUID getSaleId();
    }

    /** Provider orchestration consumes account metadata/credentials after this query returns. */
    @EntityGraph(attributePaths = "account")
    Optional<EInvoiceSubmission> findByIdAndOrganizationId(UUID id, UUID organizationId);
    @Query("select submission.id as id, submission.saleId as saleId from EInvoiceSubmission submission where submission.id=:id and submission.organization.id=:organizationId")
    Optional<SubmissionSaleIdentity> findSaleIdentityByIdAndOrganizationId(@Param("id") UUID id,
                                                                           @Param("organizationId") UUID organizationId);
    List<EInvoiceSubmission> findAllByOrganizationIdOrderByCreatedAtDesc(UUID organizationId);
    /** Read-only preview history; issuance eligibility uses the separate nonterminal query below. */
    Optional<EInvoiceSubmission> findFirstByOrganizationIdAndSaleIdOrderByCreatedAtDesc(
            UUID organizationId, UUID saleId);
    Optional<EInvoiceSubmission> findFirstByOrganizationIdAndSaleIdAndStatusNotInOrderByCreatedAtDesc(
            UUID organizationId, UUID saleId, List<EInvoiceSubmissionStatus> terminalStatuses);
    long countByOrganizationIdAndSaleIdAndStatusNotIn(
            UUID organizationId, UUID saleId, List<EInvoiceSubmissionStatus> terminalStatuses);
    boolean existsByOrganizationIdAndInvoiceNumber(UUID organizationId, String invoiceNumber);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select submission from EInvoiceSubmission submission where submission.id=:id and submission.organization.id=:organizationId")
    Optional<EInvoiceSubmission> findByIdForUpdate(@Param("id") UUID id, @Param("organizationId") UUID organizationId);
}
