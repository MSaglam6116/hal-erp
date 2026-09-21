package com.halerp.backend.hks.integration.soap;

import com.halerp.backend.hks.application.HksResourceNotFoundException;
import com.halerp.backend.hks.application.port.HksQueryGateway;
import com.halerp.backend.hks.persistence.HksAccountRepository;
import com.halerp.backend.shared.security.CurrentUser;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class HksSoapGatewayTenantTests {
    @Test void accountFromAnotherOrganizationCannotReachSoapClient() {
        HksAccountRepository repository = mock(HksAccountRepository.class);
        CurrentUser current = mock(CurrentUser.class);
        HksReadOnlySoapClient client = mock(HksReadOnlySoapClient.class);
        UUID organizationId = UUID.randomUUID(), foreignAccountId = UUID.randomUUID();
        when(current.organizationId()).thenReturn(organizationId);
        HksSoapGatewayAdapter adapter = new HksSoapGatewayAdapter(repository, current, client);

        assertThatThrownBy(() -> adapter.query(new HksQueryGateway.QueryRequest(foreignAccountId,
                "BildirimServisTopluKunye", Map.of("BelgeNo", "X", "BildirimTarihi", "2026-09-21T00:00:00"))))
                .isInstanceOf(HksResourceNotFoundException.class);
        verify(repository).findByIdAndOrganizationId(foreignAccountId, organizationId);
        verifyNoInteractions(client);
    }
}
