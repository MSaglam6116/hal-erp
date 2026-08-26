package com.halerp.backend.financial.persistence;

import com.halerp.backend.financial.domain.*;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.UUID;

@Repository
public class FinancialAccountStore {
    private final EntityManager entityManager;
    public FinancialAccountStore(EntityManager entityManager) { this.entityManager = entityManager; }

    public FinancialAccount getOrCreate(UUID organizationId, FinancialPartyType partyType, UUID partyId) {
        UUID candidateId = UUID.randomUUID();
        Object id = entityManager.createNativeQuery("""
                INSERT INTO financial_accounts (id, organization_id, party_type, party_id, created_at)
                VALUES (:id, :organizationId, :partyType, :partyId, :createdAt)
                ON CONFLICT (organization_id, party_type, party_id)
                DO UPDATE SET party_id = EXCLUDED.party_id
                RETURNING id
                """)
                .setParameter("id", candidateId)
                .setParameter("organizationId", organizationId)
                .setParameter("partyType", partyType.name())
                .setParameter("partyId", partyId)
                .setParameter("createdAt", Instant.now())
                .getSingleResult();
        return entityManager.find(FinancialAccount.class, UUID.fromString(id.toString()));
    }
}
