package com.halerp.backend.financial.persistence;

import com.halerp.backend.financial.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.*;

public interface FinancialAccountRepository extends JpaRepository<FinancialAccount, UUID> {
    Optional<FinancialAccount> findByOrganizationIdAndPartyTypeAndPartyId(
            UUID organizationId, FinancialPartyType partyType, UUID partyId);
}
