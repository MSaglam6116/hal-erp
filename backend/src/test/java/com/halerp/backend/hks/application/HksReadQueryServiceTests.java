package com.halerp.backend.hks.application;

import com.halerp.backend.hks.application.port.HksQueryGateway;
import com.halerp.backend.hks.integration.soap.HksTransportProperties;
import com.halerp.backend.hks.persistence.HksAccountRepository;
import com.halerp.backend.shared.security.CurrentUser;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class HksReadQueryServiceTests {
    @Test void rejectsUnboundedHistoryAndAcceptsConfiguredBoundedWindow() {
        Fixture fixture = new Fixture();
        assertThatThrownBy(() -> fixture.service.query(fixture.accountId,
                HksReadQueryType.INCOMING_NOTIFICATIONS, Map.of()))
                .isInstanceOf(HksInvalidRequestException.class);
        assertThatThrownBy(() -> fixture.service.query(fixture.accountId,
                HksReadQueryType.INCOMING_NOTIFICATIONS, Map.of(
                        "BaslangicTarihi", "2026-01-01T00:00:00", "BitisTarihi", "2026-03-01T00:00:00")))
                .isInstanceOf(HksInvalidRequestException.class);

        when(fixture.gateway.query(any())).thenReturn(new HksQueryGateway.QueryResult(List.of(), false, List.of()));
        assertThat(fixture.service.query(fixture.accountId, HksReadQueryType.INCOMING_NOTIFICATIONS, Map.of(
                "BaslangicTarihi", "2026-09-01T00:00:00", "BitisTarihi", "2026-09-21T00:00:00")).readOnly())
                .isTrue();
    }

    @Test void accountIsolationIsCheckedBeforeRemoteGateway() {
        Fixture fixture = new Fixture();
        reset(fixture.accounts);
        assertThatThrownBy(() -> fixture.service.query(fixture.accountId, HksReadQueryType.REGISTERED_PERSON,
                Map.of("TcKimlikVergiNolar", "111"))).isInstanceOf(HksResourceNotFoundException.class);
        verifyNoInteractions(fixture.gateway);
    }

    private static final class Fixture {
        final UUID organizationId = UUID.randomUUID(), accountId = UUID.randomUUID();
        final HksQueryGateway gateway = mock(HksQueryGateway.class);
        final HksAccountRepository accounts = mock(HksAccountRepository.class);
        final CurrentUser current = mock(CurrentUser.class);
        final HksReadAuditService audit = mock(HksReadAuditService.class);
        final HksReadQueryService service;
        Fixture() {
            when(current.organizationId()).thenReturn(organizationId);
            when(accounts.existsByIdAndOrganizationId(accountId, organizationId)).thenReturn(true);
            service = new HksReadQueryService(gateway, accounts, current, audit, new HksTransportProperties());
        }
    }
}
