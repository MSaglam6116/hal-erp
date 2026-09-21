package com.halerp.backend.hks.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.*;
import com.halerp.backend.hks.api.dto.*;
import com.halerp.backend.hks.application.port.HksQueryGateway.ValuePresence;
import com.halerp.backend.hks.domain.*;
import com.halerp.backend.hks.persistence.*;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.shared.security.CurrentUser;
import com.halerp.backend.user.domain.AppUser;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.Instant;
import java.util.*;

@Service
public class HksIncomingObservationWriter {
    private final HksAccountRepository accounts;
    private final HksIncomingObservationRepository observations;
    private final InboundShipmentDraftRepository drafts;
    private final InboundShipmentSourceRepository sources;
    private final CurrentUser currentUser;
    private final EntityManager entityManager;
    private final AuditService audit;

    public HksIncomingObservationWriter(HksAccountRepository accounts,
            HksIncomingObservationRepository observations, InboundShipmentDraftRepository drafts,
            InboundShipmentSourceRepository sources, CurrentUser currentUser, EntityManager entityManager,
            AuditService audit) {
        this.accounts = accounts;
        this.observations = observations;
        this.drafts = drafts;
        this.sources = sources;
        this.currentUser = currentUser;
        this.entityManager = entityManager;
        this.audit = audit;
    }

    @Transactional
    public WriteResult persist(UUID accountId, String sourceOperation, HksIncomingSourceRole sourceRole,
            List<HksQueryRowResponse> rows) {
        UUID organizationId = currentUser.organizationId();
        HksAccount account = accounts.findByIdForUpdate(accountId, organizationId)
                .orElseThrow(HksResourceNotFoundException::new);
        Organization organization = account.getOrganization();
        AppUser actor = entityManager.getReference(AppUser.class, currentUser.userId());
        List<HksIncomingObservation> result = new ArrayList<>();
        int replay = 0;
        int changed = 0;
        Instant now = Instant.now();
        for (HksQueryRowResponse row : rows) {
            String hash = hash(row);
            String correlation = correlation(row, hash);
            Optional<HksIncomingObservation> replayed = observations
                    .findByOrganizationIdAndAccountIdAndSourceOperationAndCorrelationKeyAndContentHash(
                            organizationId, accountId, sourceOperation, correlation, hash);
            if (replayed.isPresent()) {
                result.add(replayed.get());
                replay++;
                continue;
            }
            HksIncomingObservation previous = observations
                    .findFirstByOrganizationIdAndAccountIdAndSourceOperationAndCorrelationKeyOrderByObservationSequenceDesc(
                            organizationId, accountId, sourceOperation, correlation).orElse(null);
            HksIncomingObservation observation = new HksIncomingObservation(organization, account, sourceOperation,
                    correlation, hash, previous == null ? 1 : previous.getObservationSequence() + 1, previous,
                    facts(row), now, actor);
            observations.saveAndFlush(observation);
            result.add(observation);
            if (previous != null) {
                changed++;
                List<UUID> affected = observations.findDraftIdsByCorrelation(
                        organizationId, accountId, sourceOperation, correlation);
                for (UUID draftId : affected) drafts.findForUpdate(draftId, organizationId)
                        .ifPresent(InboundShipmentDraft::markRemoteChanged);
                if (affected.size() == 1 && !sources.existsByObservationId(observation.getId())) {
                    InboundShipmentDraft draft = drafts.findForUpdate(affected.getFirst(), organizationId).orElseThrow();
                    sources.save(new InboundShipmentSource(draft, observation, sourceRole, now));
                }
            }
        }
        audit.record(organizationId, null, AuditEntityType.HKS_INCOMING_OBSERVATION, accountId,
                AuditAction.IMPORT, Map.of("operation", sourceOperation, "observationCount", rows.size(),
                        "newObservationCount", rows.size() - replay, "replayCount", replay,
                        "changedObservationCount", changed));
        return new WriteResult(List.copyOf(result), rows.size() - replay, replay, changed);
    }

    private static HksIncomingObservation.RemoteFacts facts(HksQueryRowResponse row) {
        return new HksIncomingObservation.RemoteFacts(
                text(row, "UniqueId"), first(row, "KunyeNo", "MalinKunyeNo"),
                first(row, "BildirimTarihi", "KayitTarihi"), text(row, "AracPlakaNo"),
                text(row, "BelgeNo"), text(row, "BelgeTipi"),
                first(row, "BildirimciTcKimlikVergiNo", "TcKimlikVergiNo"), text(row, "Bildirimci"),
                text(row, "UreticiTcKimlikVergiNo"), text(row, "UreticisininAdUnvani"),
                first(row, "MalinSahibiTcKimlikVergiNo", "MalinSahibiTcVergiNo"), text(row, "MalinSahibAdi"),
                text(row, "GidecekIsyeriId"), text(row, "MalinKodNo"), text(row, "MalinCinsKodNo"),
                text(row, "MalinAdi"), first(row, "MalinCinsi", "MalinCinsAdi"),
                text(row, "MiktarBirimId"), first(row, "MiktarBirimiAd", "MiktarBirimAd"),
                text(row, "UretimSekliId"), text(row, "UretimSekliAdi"), text(row, "UretimYeri"),
                text(row, "UretimTarihi"), text(row, "Nereden"), text(row, "Nereye"),
                decimal(row, "MalinMiktari", "MalinMiktar"), decimal(row, "KalanMiktar"),
                decimal(row, "MalinAlisFiyat", "MalinSatisFiyati"));
    }

    private static String correlation(HksQueryRowResponse row, String hash) {
        String uniqueId = text(row, "UniqueId");
        String kunye = first(row, "KunyeNo", "MalinKunyeNo");
        if (uniqueId != null) return "UID:" + uniqueId + "|K:" + Objects.toString(kunye, "-");
        if (kunye != null) return "K:" + kunye;
        if (row.externalIdentity() != null && !row.externalIdentity().isBlank()) return "REMOTE:" + row.externalIdentity().trim();
        return "CONTENT:" + hash;
    }

    private static String hash(HksQueryRowResponse row) {
        StringBuilder canonical = new StringBuilder();
        row.values().entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entry -> {
            HksQueryValueResponse value = entry.getValue();
            canonical.append(entry.getKey()).append('=');
            if (value == null || value.presence() == ValuePresence.NIL) canonical.append("<nil>");
            else canonical.append(Objects.toString(value.lexicalValue(), ""));
            canonical.append('\n');
        });
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(canonical.toString().getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }

    private static String first(HksQueryRowResponse row, String... fields) {
        for (String field : fields) { String value = text(row, field); if (value != null) return value; }
        return null;
    }
    private static String text(HksQueryRowResponse row, String field) {
        HksQueryValueResponse value = row.values().get(field);
        return value == null || value.presence() != ValuePresence.VALUE || value.lexicalValue() == null
                || value.lexicalValue().isBlank() ? null : value.lexicalValue().trim();
    }
    private static BigDecimal decimal(HksQueryRowResponse row, String... fields) {
        for (String field : fields) {
            HksQueryValueResponse value = row.values().get(field);
            if (value != null && value.presence() == ValuePresence.VALUE) {
                if (value.decimalValue() != null) return value.decimalValue();
                if (value.lexicalValue() != null) return new BigDecimal(value.lexicalValue().trim());
            }
        }
        return null;
    }

    public record WriteResult(List<HksIncomingObservation> observations, int newCount, int replayCount,
                              int changedCount) {}
}
