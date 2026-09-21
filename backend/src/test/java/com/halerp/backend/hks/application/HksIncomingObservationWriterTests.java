package com.halerp.backend.hks.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.hks.api.dto.*;
import com.halerp.backend.hks.application.port.HksQueryGateway.ValuePresence;
import com.halerp.backend.hks.domain.*;
import com.halerp.backend.hks.persistence.*;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.shared.security.CurrentUser;
import com.halerp.backend.user.domain.AppUser;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.*;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class HksIncomingObservationWriterTests {
    private final HksAccountRepository accounts = mock(HksAccountRepository.class);
    private final HksIncomingObservationRepository observations = mock(HksIncomingObservationRepository.class);
    private final InboundShipmentDraftRepository drafts = mock(InboundShipmentDraftRepository.class);
    private final InboundShipmentSourceRepository sources = mock(InboundShipmentSourceRepository.class);
    private final CurrentUser current = mock(CurrentUser.class);
    private final EntityManager entityManager = mock(EntityManager.class);
    private final AuditService audit = mock(AuditService.class);
    private final HksIncomingObservationWriter writer = new HksIncomingObservationWriter(
            accounts, observations, drafts, sources, current, entityManager, audit);
    private UUID organizationId;
    private UUID accountId;
    private HksAccount account;

    @BeforeEach
    void setUp() {
        organizationId = UUID.randomUUID(); accountId = UUID.randomUUID();
        Organization organization = mock(Organization.class);
        account = mock(HksAccount.class);
        when(organization.getId()).thenReturn(organizationId);
        when(account.getId()).thenReturn(accountId);
        when(account.getOrganization()).thenReturn(organization);
        when(current.organizationId()).thenReturn(organizationId);
        when(current.userId()).thenReturn(UUID.randomUUID());
        when(accounts.findByIdForUpdate(accountId, organizationId)).thenReturn(Optional.of(account));
        when(observations.findDraftIdsByCorrelation(any(), any(), anyString(), anyString())).thenReturn(List.of());
    }

    @Test
    void importsNormalizedObservationWithDecimalSafeQuantity() {
        var result = writer.persist(accountId, operation(), HksIncomingSourceRole.PRIMARY,
                List.of(row("uid-1", "100", "500.125")));
        ArgumentCaptor<HksIncomingObservation> saved = ArgumentCaptor.forClass(HksIncomingObservation.class);
        verify(observations).saveAndFlush(saved.capture());
        assertAll(
                () -> assertEquals(1, result.newCount()),
                () -> assertEquals(new BigDecimal("500.125"), saved.getValue().getDeclaredQuantity()),
                () -> assertEquals("UID:uid-1|K:100", saved.getValue().getCorrelationKey()),
                () -> assertEquals("100", saved.getValue().getExternalKunyeNo()));
    }

    @Test
    void replayReturnsExistingEvidenceWithoutInsert() {
        HksIncomingObservation existing = mock(HksIncomingObservation.class);
        when(observations.findByOrganizationIdAndAccountIdAndSourceOperationAndCorrelationKeyAndContentHash(
                eq(organizationId), eq(accountId), eq(operation()), eq("UID:uid-1|K:100"), anyString()))
                .thenReturn(Optional.of(existing));
        var result = writer.persist(accountId, operation(), HksIncomingSourceRole.PRIMARY,
                List.of(row("uid-1", "100", "500")));
        assertAll(() -> assertEquals(0, result.newCount()), () -> assertEquals(1, result.replayCount()),
                () -> assertSame(existing, result.observations().getFirst()));
        verify(observations, never()).saveAndFlush(any());
    }

    @Test
    void changedRemoteContentCreatesNextImmutableVersion() {
        HksIncomingObservation previous = mock(HksIncomingObservation.class);
        when(previous.getObservationSequence()).thenReturn(4);
        when(observations.findFirstByOrganizationIdAndAccountIdAndSourceOperationAndCorrelationKeyOrderByObservationSequenceDesc(
                organizationId, accountId, operation(), "UID:uid-1|K:100")).thenReturn(Optional.of(previous));
        var result = writer.persist(accountId, operation(), HksIncomingSourceRole.PRIMARY,
                List.of(row("uid-1", "100", "492")));
        ArgumentCaptor<HksIncomingObservation> saved = ArgumentCaptor.forClass(HksIncomingObservation.class);
        verify(observations).saveAndFlush(saved.capture());
        assertAll(() -> assertEquals(1, result.changedCount()),
                () -> assertEquals(5, saved.getValue().getObservationSequence()),
                () -> assertSame(previous, saved.getValue().getSupersedes()),
                () -> assertEquals(new BigDecimal("492"), saved.getValue().getDeclaredQuantity()));
    }

    @Test
    void duplicateUniqueIdWithDifferentKunyeIsPreservedSeparately() {
        writer.persist(accountId, operation(), HksIncomingSourceRole.PRIMARY,
                List.of(row("duplicate", "100", "10"), row("duplicate", "200", "20")));
        ArgumentCaptor<HksIncomingObservation> saved = ArgumentCaptor.forClass(HksIncomingObservation.class);
        verify(observations, times(2)).saveAndFlush(saved.capture());
        assertEquals(Set.of("UID:duplicate|K:100", "UID:duplicate|K:200"),
                new HashSet<>(saved.getAllValues().stream().map(HksIncomingObservation::getCorrelationKey).toList()));
    }

    @Test
    void missingUniqueIdFallsBackToOpaqueKunyeIdentity() {
        writer.persist(accountId, operation(), HksIncomingSourceRole.PRIMARY, List.of(row(null, "900", "2")));
        ArgumentCaptor<HksIncomingObservation> saved = ArgumentCaptor.forClass(HksIncomingObservation.class);
        verify(observations).saveAndFlush(saved.capture());
        assertEquals("K:900", saved.getValue().getCorrelationKey());
    }

    @Test
    void sameRemoteIdentityIsScopedToAccountAndOrganization() {
        writer.persist(accountId, operation(), HksIncomingSourceRole.PRIMARY, List.of(row("shared", "1", "2")));
        verify(observations).findByOrganizationIdAndAccountIdAndSourceOperationAndCorrelationKeyAndContentHash(
                eq(organizationId), eq(accountId), eq(operation()), eq("UID:shared|K:1"), anyString());
        verify(accounts).findByIdForUpdate(accountId, organizationId);
    }

    @Test
    void rowsWithoutAnyRemoteIdentityUseStableContentFingerprint() {
        writer.persist(accountId, operation(), HksIncomingSourceRole.PRIMARY, List.of(row(null, null, "2")));
        ArgumentCaptor<HksIncomingObservation> saved = ArgumentCaptor.forClass(HksIncomingObservation.class);
        verify(observations).saveAndFlush(saved.capture());
        assertTrue(saved.getValue().getCorrelationKey().matches("CONTENT:[0-9a-f]{64}"));
    }

    private static String operation() { return "BildirimServisBildirimciyeYapilanBildirimListesi"; }
    private static HksQueryRowResponse row(String uniqueId, String kunye, String quantity) {
        Map<String, HksQueryValueResponse> values = new LinkedHashMap<>();
        if (uniqueId != null) values.put("UniqueId", text(uniqueId));
        if (kunye != null) values.put("KunyeNo", text(kunye));
        values.put("MalinMiktari", new HksQueryValueResponse(ValuePresence.VALUE, quantity, new BigDecimal(quantity)));
        values.put("MiktarBirimAd", text("KG"));
        values.put("AracPlakaNo", text("SYNTHETIC-PLATE"));
        values.put("BelgeNo", text("SYNTHETIC-DOC"));
        values.put("BildirimTarihi", text("2026-09-21T10:00:00"));
        return new HksQueryRowResponse(null, values);
    }
    private static HksQueryValueResponse text(String value) {
        return new HksQueryValueResponse(ValuePresence.VALUE, value, null);
    }
}
