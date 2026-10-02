package com.halerp.backend.hks.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.hks.application.port.HksReferenceGateway;
import com.halerp.backend.hks.domain.*;
import com.halerp.backend.hks.persistence.*;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.shared.security.CurrentUser;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class HksReferenceCacheWriterTests {
    @Test void successfulSyncCreatesAccountScopedObservationWithExternalStringIdentity() {
        Fixture fixture = new Fixture();
        when(fixture.entries.findAllByOrganizationIdAndAccountIdAndDatasetAndParentExternalIdOrderByDisplayNameAscExternalIdAsc(
                fixture.organizationId, fixture.accountId, "URUNLER", "")).thenReturn(List.of());
        when(fixture.states.findForUpdate(fixture.organizationId, fixture.accountId, "URUNLER", ""))
                .thenReturn(Optional.empty());
        when(fixture.states.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));

        fixture.writer.success(fixture.accountId, "URUNLER", "", "", "UrunServiceUrunler",
                new HksReferenceGateway.ReferenceResult(List.of(new HksReferenceGateway.ReferenceEntry("00042", null, "Çağla",
                        Map.of("Id", "00042", "UrunAdi", "Çağla"))), false));

        ArgumentCaptor<HksReferenceEntry> entry = ArgumentCaptor.forClass(HksReferenceEntry.class);
        verify(fixture.entries).save(entry.capture());
        assertThat(entry.getValue().getExternalId()).isEqualTo("00042");
        assertThat(entry.getValue().getDisplayName()).isEqualTo("Çağla");
        assertThat(entry.getValue().getContentHash()).hasSize(64);
        verify(fixture.entries, never()).delete(any());
        verify(fixture.entries, never()).deleteAll();
    }

    @Test void unexpectedEmptyRefreshKeepsCacheAndMarksPriorSuccessStale() {
        Fixture fixture = new Fixture();
        HksReferenceEntry existing = mock(HksReferenceEntry.class);
        when(fixture.entries.findAllByOrganizationIdAndAccountIdAndDatasetAndParentExternalIdOrderByDisplayNameAscExternalIdAsc(
                fixture.organizationId, fixture.accountId, "ILLER", "")).thenReturn(List.of(existing));
        HksReferenceSyncState state = new HksReferenceSyncState(fixture.organization, fixture.account, "ILLER", "");
        state.success(Instant.now().minusSeconds(60), 1);
        when(fixture.states.findForUpdate(fixture.organizationId, fixture.accountId, "ILLER", ""))
                .thenReturn(Optional.of(state));

        fixture.writer.success(fixture.accountId, "ILLER", "", "", "GenelServisIller", new HksReferenceGateway.ReferenceResult(List.of(), false));

        assertThat(state.getStatus()).isEqualTo(HksReferenceSyncStatus.STALE);
        assertThat(state.getLastFailureCategory()).isEqualTo("DATA_QUALITY_ERROR");
        assertThat(state.getLastRemoteErrorCode()).isEqualTo("EMPTY_RESULT");
        verify(fixture.entries, never()).delete(any());
        verify(existing, never()).markNotObserved();
    }

    @Test void firstTruncatedSyncCannotRecordSuccessfulEvidenceOrModifyEntries() {
        Fixture fixture = new Fixture();
        when(fixture.states.findForUpdate(fixture.organizationId, fixture.accountId, "ILLER", ""))
                .thenReturn(Optional.empty());
        when(fixture.states.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));

        fixture.writer.success(fixture.accountId, "ILLER", "", "", "GenelServisIller",
                new HksReferenceGateway.ReferenceResult(List.of(new HksReferenceGateway.ReferenceEntry(
                        "1", null, "Synthetic", Map.of("Id", "1"))), true));

        ArgumentCaptor<HksReferenceSyncState> state = ArgumentCaptor.forClass(HksReferenceSyncState.class);
        verify(fixture.states).save(state.capture());
        assertThat(state.getValue().getStatus()).isEqualTo(HksReferenceSyncStatus.SYNC_FAILED);
        assertThat(state.getValue().getLastRemoteErrorCode()).isEqualTo("TRUNCATED_RESULT");
        assertThat(state.getValue().getLastSuccessfulSyncAt()).isNull();
        verifyNoInteractions(fixture.entries);
    }

    private static final class Fixture {
        final UUID organizationId = UUID.randomUUID();
        final UUID accountId = UUID.randomUUID();
        final HksReferenceEntryRepository entries = mock(HksReferenceEntryRepository.class);
        final HksReferenceSyncStateRepository states = mock(HksReferenceSyncStateRepository.class);
        final HksAccountRepository accounts = mock(HksAccountRepository.class);
        final CurrentUser current = mock(CurrentUser.class);
        final AuditService audit = mock(AuditService.class);
        final Organization organization = mock(Organization.class);
        final HksAccount account = mock(HksAccount.class);
        final HksReferenceCacheWriter writer;
        Fixture() {
            when(current.organizationId()).thenReturn(organizationId);
            when(organization.getId()).thenReturn(organizationId);
            when(account.getId()).thenReturn(accountId);
            when(account.getOrganization()).thenReturn(organization);
            when(accounts.findByIdAndOrganizationId(accountId, organizationId)).thenReturn(Optional.of(account));
            writer = new HksReferenceCacheWriter(entries, states, accounts, current, audit);
        }
    }
}
