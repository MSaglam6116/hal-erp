package com.halerp.backend.einvoice.persistence;

import com.halerp.backend.einvoice.domain.EInvoiceTaxpayerCheck;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface EInvoiceTaxpayerCheckRepository extends JpaRepository<EInvoiceTaxpayerCheck, UUID> {
    Optional<EInvoiceTaxpayerCheck> findByOrganizationIdAndVkn(UUID organizationId, String vkn);
}
