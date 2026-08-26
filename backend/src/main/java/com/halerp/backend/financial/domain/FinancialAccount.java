package com.halerp.backend.financial.domain;

import com.halerp.backend.organization.domain.Organization;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "financial_accounts", uniqueConstraints = @UniqueConstraint(
        name = "uk_financial_accounts_party", columnNames = {"organization_id", "party_type", "party_id"}))
public class FinancialAccount {
    @Id
    private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false)
    private Organization organization;
    @Enumerated(EnumType.STRING) @Column(name = "party_type", nullable = false, length = 20)
    private FinancialPartyType partyType;
    @Column(name = "party_id", nullable = false)
    private UUID partyId;
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected FinancialAccount() {}
    public UUID getId() { return id; }
    public Organization getOrganization() { return organization; }
    public FinancialPartyType getPartyType() { return partyType; }
    public UUID getPartyId() { return partyId; }
    public Instant getCreatedAt() { return createdAt; }
}
