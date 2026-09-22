package com.halerp.backend.hks.domain;

import com.halerp.backend.organization.domain.Organization;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "inbound_shipment_sources")
public class InboundShipmentSource {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "organization_id", nullable = false) private Organization organization;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "account_id", nullable = false) private HksAccount account;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "draft_id", nullable = false) private InboundShipmentDraft draft;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "observation_id", nullable = false) private HksIncomingObservation observation;
    @Enumerated(EnumType.STRING) @Column(name = "source_role", nullable = false, length = 30) private HksIncomingSourceRole sourceRole;
    @Column(name = "attached_at", nullable = false, updatable = false) private Instant attachedAt;

    protected InboundShipmentSource() {}
    public InboundShipmentSource(InboundShipmentDraft draft, HksIncomingObservation observation,
            HksIncomingSourceRole sourceRole, Instant attachedAt) {
        this.organization = draft.getOrganization();
        this.account = draft.getAccount();
        this.draft = draft;
        this.observation = observation;
        this.sourceRole = sourceRole;
        this.attachedAt = attachedAt;
    }
    public UUID getId() { return id; }
    public InboundShipmentDraft getDraft() { return draft; }
    public HksIncomingObservation getObservation() { return observation; }
    public HksIncomingSourceRole getSourceRole() { return sourceRole; }
    public Instant getAttachedAt() { return attachedAt; }
}
