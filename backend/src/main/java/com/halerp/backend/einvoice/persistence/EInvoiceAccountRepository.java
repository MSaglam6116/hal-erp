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
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select account from EInvoiceAccount account where account.id=:id and account.organization.id=:organizationId")
    Optional<EInvoiceAccount> findByIdForUpdate(@Param("id") UUID id, @Param("organizationId") UUID organizationId);
}
