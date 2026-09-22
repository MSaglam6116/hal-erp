package com.halerp.backend.hks.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.AuditAction;
import com.halerp.backend.hks.api.dto.HksKunyeResponse;
import com.halerp.backend.hks.domain.*;
import com.halerp.backend.hks.persistence.*;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.shared.security.CurrentUser;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Phase 5A service-layer tenant isolation, evidence provenance and concurrency-safety tests. */
class HksKunyeServiceTests {

    @Test void discoverFromObservationCreatesKunyeAndRecordsEvidenceProvenanceInAudit() {
        Fixture fixture = new Fixture();
        UUID observationId = UUID.randomUUID();
        HksIncomingObservation observation = fixture.observation(observationId, "K-1", Instant.now(), null, null, null, null, null);
        when(fixture.observationRepository.findByIdAndOrganizationIdAndAccountId(observationId, fixture.organizationId, fixture.accountId))
                .thenReturn(Optional.of(observation));
        when(fixture.repository.findForUpdateByExternalKunyeNo(fixture.organizationId, fixture.accountId, "K-1"))
                .thenReturn(Optional.empty());
        when(fixture.repository.saveAndFlush(any())).thenAnswer(fixture::persist);

        HksKunyeResponse response = fixture.service.discoverFromObservation(fixture.accountId, observationId);

        assertThat(response.externalKunyeNo()).isEqualTo("K-1");
        assertThat(response.status()).isEqualTo(HksKunyeStatus.DISCOVERED);
        ArgumentCaptor<Map> metadata = ArgumentCaptor.forClass(Map.class);
        verify(fixture.auditService).record(eq(fixture.organizationId), isNull(), any(), any(),
                eq(AuditAction.CREATE), metadata.capture());
        assertThat(metadata.getValue()).containsEntry("sourceType", "HKS_INCOMING_OBSERVATION")
                .containsEntry("sourceId", observationId);
    }

    @Test void repeatedDiscoveryOnSameKunyeUpdatesRatherThanRecreatesAndAuditsEachEvidenceSource() {
        Fixture fixture = new Fixture();
        HksKunye existing = fixture.newKunye("K-1");
        UUID observationId = UUID.randomUUID();
        HksIncomingObservation observation = fixture.observation(observationId, "K-1", Instant.now(), null, null, null, null, null);
        when(fixture.observationRepository.findByIdAndOrganizationIdAndAccountId(observationId, fixture.organizationId, fixture.accountId))
                .thenReturn(Optional.of(observation));
        when(fixture.repository.findForUpdateByExternalKunyeNo(fixture.organizationId, fixture.accountId, "K-1"))
                .thenReturn(Optional.of(existing));
        when(fixture.repository.saveAndFlush(any())).thenAnswer(fixture::persist);

        fixture.service.discoverFromObservation(fixture.accountId, observationId);

        verify(fixture.auditService).record(eq(fixture.organizationId), isNull(), any(), any(), eq(AuditAction.UPDATE), any());
        verify(fixture.repository).saveAndFlush(same(existing));
    }

    @Test void concurrentFirstTimeDiscoveryRetriesAgainstWinningRowInsteadOfLosingEvidence() {
        Fixture fixture = new Fixture();
        UUID observationId = UUID.randomUUID();
        HksIncomingObservation observation = fixture.observation(observationId, "K-1", Instant.now(), null, null, null, null, null);
        when(fixture.observationRepository.findByIdAndOrganizationIdAndAccountId(observationId, fixture.organizationId, fixture.accountId))
                .thenReturn(Optional.of(observation));
        HksKunye winnerRow = fixture.newKunye("K-1");
        when(fixture.repository.findForUpdateByExternalKunyeNo(fixture.organizationId, fixture.accountId, "K-1"))
                .thenReturn(Optional.empty(), Optional.of(winnerRow));
        when(fixture.repository.saveAndFlush(any()))
                .thenThrow(new DataIntegrityViolationException("duplicate key"))
                .thenAnswer(fixture::persist);

        HksKunyeResponse response = fixture.service.discoverFromObservation(fixture.accountId, observationId);

        assertThat(response.externalKunyeNo()).isEqualTo("K-1");
        verify(fixture.repository, times(2)).saveAndFlush(any());
        verify(fixture.repository, times(2)).findForUpdateByExternalKunyeNo(fixture.organizationId, fixture.accountId, "K-1");
    }

    @Test void secondConsecutiveConflictAfterRetryIsSurfacedRatherThanLoopingForever() {
        Fixture fixture = new Fixture();
        UUID observationId = UUID.randomUUID();
        HksIncomingObservation observation = fixture.observation(observationId, "K-1", Instant.now(), null, null, null, null, null);
        when(fixture.observationRepository.findByIdAndOrganizationIdAndAccountId(observationId, fixture.organizationId, fixture.accountId))
                .thenReturn(Optional.of(observation));
        when(fixture.repository.findForUpdateByExternalKunyeNo(fixture.organizationId, fixture.accountId, "K-1"))
                .thenReturn(Optional.empty());
        when(fixture.repository.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("duplicate key"));

        assertThatThrownBy(() -> fixture.service.discoverFromObservation(fixture.accountId, observationId))
                .isInstanceOf(HksConfigurationConflictException.class);
        verify(fixture.repository, times(2)).saveAndFlush(any());
    }

    @Test void confirmFromNotificationRejectsNonConfirmedNotificationWithoutTouchingRepository() {
        Fixture fixture = new Fixture();
        UUID notificationId = UUID.randomUUID();
        HksNotification pending = fixture.notification(notificationId, HksNotificationStatus.SENDING, "K-1", null, null);
        when(fixture.notificationRepository.findByIdAndOrganizationId(notificationId, fixture.organizationId))
                .thenReturn(Optional.of(pending));

        assertThatThrownBy(() -> fixture.service.confirmFromNotification(notificationId))
                .isInstanceOf(HksInvalidRequestException.class);
        verify(fixture.repository, never()).saveAndFlush(any());
        verifyNoInteractions(fixture.auditService);
    }

    @Test void confirmFromNotificationMaterializesKunyeFromConfirmedEvidenceWithProvenance() {
        Fixture fixture = new Fixture();
        UUID notificationId = UUID.randomUUID();
        HksNotification confirmed = fixture.notification(notificationId, HksNotificationStatus.CONFIRMED, "K-1", "UID-1", Instant.now());
        when(fixture.notificationRepository.findByIdAndOrganizationId(notificationId, fixture.organizationId))
                .thenReturn(Optional.of(confirmed));
        when(fixture.repository.findForUpdateByExternalKunyeNo(fixture.organizationId, fixture.accountId, "K-1"))
                .thenReturn(Optional.empty());
        when(fixture.repository.saveAndFlush(any())).thenAnswer(fixture::persist);

        HksKunyeResponse response = fixture.service.confirmFromNotification(notificationId);

        assertThat(response.externalKunyeNo()).isEqualTo("K-1");
        assertThat(response.remoteUniqueId()).isEqualTo("UID-1");
        ArgumentCaptor<Map> metadata = ArgumentCaptor.forClass(Map.class);
        verify(fixture.auditService).record(eq(fixture.organizationId), isNull(), any(), any(),
                eq(AuditAction.CREATE), metadata.capture());
        assertThat(metadata.getValue()).containsEntry("sourceType", "HKS_NOTIFICATION").containsEntry("sourceId", notificationId);
    }

    @Test void findAllRejectsAccountFromAnotherTenantWithoutLeakingExistence() {
        Fixture fixture = new Fixture();
        UUID foreignAccountId = UUID.randomUUID();
        when(fixture.accountRepository.existsByIdAndOrganizationId(foreignAccountId, fixture.organizationId)).thenReturn(false);
        assertThatThrownBy(() -> fixture.service.findAll(foreignAccountId)).isInstanceOf(HksResourceNotFoundException.class);
        verify(fixture.repository, never()).findAllByOrganizationIdAndAccountIdOrderByLastObservedAtDesc(any(), any());
    }

    @Test void findOneRejectsKunyeFromAnotherTenant() {
        Fixture fixture = new Fixture();
        UUID id = UUID.randomUUID();
        when(fixture.repository.findByIdAndOrganizationId(id, fixture.organizationId)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> fixture.service.findOne(id)).isInstanceOf(HksResourceNotFoundException.class);
    }

    @Test void verifyRejectsInvalidLifecycleTransitionWithoutPersistingIt() {
        Fixture fixture = new Fixture();
        HksKunye kunye = fixture.newKunye("K-1");
        kunye.verify();
        kunye.activate();
        UUID id = UUID.randomUUID();
        ReflectionTestUtils.setField(kunye, "id", id);
        when(fixture.repository.findForUpdate(id, fixture.organizationId)).thenReturn(Optional.of(kunye));

        assertThatThrownBy(() -> fixture.service.verify(id)).isInstanceOf(IllegalStateException.class);
        verify(fixture.repository, never()).saveAndFlush(any());
    }

    /** Shared Mockito wiring for tenant, account and evidence fixtures used across the tests above. */
    private static final class Fixture {
        final HksKunyeRepository repository = mock(HksKunyeRepository.class);
        final HksAccountRepository accountRepository = mock(HksAccountRepository.class);
        final HksIncomingObservationRepository observationRepository = mock(HksIncomingObservationRepository.class);
        final HksNotificationRepository notificationRepository = mock(HksNotificationRepository.class);
        final CurrentUser currentUser = mock(CurrentUser.class);
        final AuditService auditService = mock(AuditService.class);
        final UUID organizationId = UUID.randomUUID();
        final UUID accountId = UUID.randomUUID();
        final Organization organization = mock(Organization.class);
        final HksAccount account = mock(HksAccount.class);
        final HksKunyeService service;

        Fixture() {
            when(organization.getId()).thenReturn(organizationId);
            when(account.getId()).thenReturn(accountId);
            when(account.getOrganization()).thenReturn(organization);
            when(currentUser.organizationId()).thenReturn(organizationId);
            when(accountRepository.findByIdAndOrganizationId(accountId, organizationId)).thenReturn(Optional.of(account));
            when(accountRepository.existsByIdAndOrganizationId(accountId, organizationId)).thenReturn(true);
            service = new HksKunyeService(repository, accountRepository, observationRepository,
                    notificationRepository, currentUser, auditService, null);
            ReflectionTestUtils.setField(service, "self", service);
        }

        HksKunye newKunye(String externalKunyeNo) {
            return new HksKunye(organization, account, externalKunyeNo, "URUNLER", Instant.now());
        }

        Object persist(org.mockito.invocation.InvocationOnMock invocation) {
            HksKunye kunye = invocation.getArgument(0);
            if (ReflectionTestUtils.getField(kunye, "id") == null) {
                ReflectionTestUtils.setField(kunye, "id", UUID.randomUUID());
            }
            return kunye;
        }

        HksIncomingObservation observation(UUID id, String externalKunyeNo, Instant observedAt, String remoteUniqueId,
                String productExternalId, String varietyExternalId, String quantityUnitExternalId, java.math.BigDecimal declaredQuantity) {
            HksIncomingObservation value = mock(HksIncomingObservation.class);
            when(value.getId()).thenReturn(id);
            when(value.getOrganization()).thenReturn(organization);
            when(value.getAccount()).thenReturn(account);
            when(value.getExternalKunyeNo()).thenReturn(externalKunyeNo);
            when(value.getSourceOperation()).thenReturn("URUNLER");
            when(value.getObservedAt()).thenReturn(observedAt);
            when(value.getRemoteUniqueId()).thenReturn(remoteUniqueId);
            when(value.getProductExternalId()).thenReturn(productExternalId);
            when(value.getVarietyExternalId()).thenReturn(varietyExternalId);
            when(value.getQuantityUnitExternalId()).thenReturn(quantityUnitExternalId);
            when(value.getDeclaredQuantity()).thenReturn(declaredQuantity);
            return value;
        }

        HksNotification notification(UUID id, HksNotificationStatus status, String returnedKunyeNo,
                String returnedUniqueId, Instant confirmedAt) {
            HksNotification value = mock(HksNotification.class);
            when(value.getId()).thenReturn(id);
            when(value.getOrganization()).thenReturn(organization);
            when(value.getAccount()).thenReturn(account);
            when(value.getStatus()).thenReturn(status);
            when(value.getReturnedKunyeNo()).thenReturn(returnedKunyeNo);
            when(value.getReturnedUniqueId()).thenReturn(returnedUniqueId);
            when(value.getConfirmedAt()).thenReturn(confirmedAt);
            return value;
        }
    }
}
