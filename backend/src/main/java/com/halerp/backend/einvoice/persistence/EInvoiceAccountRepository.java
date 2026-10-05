package com.halerp.backend.einvoice.persistence;

import com.halerp.backend.einvoice.domain.EInvoiceAccount;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EInvoiceAccountRepository extends JpaRepository<EInvoiceAccount, UUID> {
    Optional<EInvoiceAccount> findByIdAndOrganizationId(UUID id, UUID organizationId);
    boolean existsByIdAndOrganizationId(UUID id, UUID organizationId);
    List<EInvoiceAccount> findAllByOrganizationIdOrderByLabelAsc(UUID organizationId);
    Optional<EInvoiceAccount> findFirstByOrganizationIdAndEnabledTrueOrderByLabelAsc(UUID organizationId);
    List<EInvoiceAccount> findAllByOrganizationIdAndSenderVknAndEnabledTrueOrderByLabelAsc(UUID organizationId, String senderVkn);
    Optional<EInvoiceAccount> findByOrganizationIdAndLabel(UUID organizationId, String label);
    /** A tax identity must identify exactly one company; ambiguous identities fail closed. */
    @Query("select account from EInvoiceAccount account, Company company where company.id=:companyId "
            + "and company.organization.id=:organizationId and account.organization.id=:organizationId "
            + "and account.senderVkn=company.taxNumber and account.enabled=true "
            + "and ((:mockMode=true and account.environmentProfile='DEMO') "
            + "or (:mockMode=false and (account.environmentProfile is null or account.environmentProfile<>'DEMO'))) "
            + "and not exists (select other.id from Company other where other.organization.id=:organizationId "
            + "and other.taxNumber=company.taxNumber and other.id<>company.id) order by account.label")
    List<EInvoiceAccount> findEligibleForCompany(@Param("organizationId") UUID organizationId,
                                               @Param("companyId") UUID companyId, @Param("mockMode") boolean mockMode);
    /** Reconciliation may use a disabled historical account, but never another company's identity. */
    @Query("select (count(account)>0) from EInvoiceAccount account, Sale sale "
            + "where account.id=:accountId and account.organization.id=:organizationId "
            + "and sale.id=:saleId and sale.organization.id=:organizationId "
            + "and sale.company.organization.id=:organizationId and account.senderVkn=sale.company.taxNumber "
            + "and not exists (select other.id from Company other where other.organization.id=:organizationId "
            + "and other.taxNumber=sale.company.taxNumber and other.id<>sale.company.id)")
    boolean belongsToSaleCompany(@Param("accountId") UUID accountId, @Param("saleId") UUID saleId,
                                 @Param("organizationId") UUID organizationId);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select account from EInvoiceAccount account where account.id=:id and account.organization.id=:organizationId")
    Optional<EInvoiceAccount> findByIdForUpdate(@Param("id") UUID id, @Param("organizationId") UUID organizationId);
}
