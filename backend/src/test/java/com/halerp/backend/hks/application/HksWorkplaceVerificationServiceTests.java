package com.halerp.backend.hks.application;

import com.halerp.backend.hks.api.dto.HksWorkplaceMappingResponse;
import com.halerp.backend.hks.application.port.HksQueryGateway;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class HksWorkplaceVerificationServiceTests {
    @Test void verifiesOnlyExactExternalTypeAndIdAndNeverRemaps() {
        HksWorkplaceMappingService mappings = mock(HksWorkplaceMappingService.class);
        HksQueryGateway gateway = mock(HksQueryGateway.class);
        UUID mappingId = UUID.randomUUID(), accountId = UUID.randomUUID();
        when(mappings.verificationTarget(mappingId)).thenReturn(new HksWorkplaceMappingService.VerificationTarget(
                mappingId, accountId, "DEPO", "0007", "Merkez Depo"));
        when(gateway.query(any())).thenReturn(new HksQueryGateway.QueryResult(List.of(
                row("7", "Other"), row("0007", "Merkez Depo")), false, List.of()));
        HksWorkplaceMappingResponse expected = mock(HksWorkplaceMappingResponse.class);
        when(mappings.recordRemoteVerification(mappingId, true, "Merkez Depo")).thenReturn(expected);

        assertThat(new HksWorkplaceVerificationService(mappings, gateway).verify(mappingId, "1111111111"))
                .isSameAs(expected);
        verify(mappings).recordRemoteVerification(mappingId, true, "Merkez Depo");
        var request = org.mockito.ArgumentCaptor.forClass(HksQueryGateway.QueryRequest.class);
        verify(gateway).query(request.capture());
        assertThat(request.getValue().queryType()).isEqualTo("GenelServisDepolar");
        assertThat(request.getValue().criteria()).containsEntry("TcKimlikVergiNo", "1111111111");
    }

    @Test void missingRemoteEntryIsMarkedMissingAndNotMappedToNearestResult() {
        HksWorkplaceMappingService mappings = mock(HksWorkplaceMappingService.class);
        HksQueryGateway gateway = mock(HksQueryGateway.class);
        UUID mappingId = UUID.randomUUID(), accountId = UUID.randomUUID();
        when(mappings.verificationTarget(mappingId)).thenReturn(new HksWorkplaceMappingService.VerificationTarget(
                mappingId, accountId, "SUBE", "wanted", "Same Display"));
        when(gateway.query(any())).thenReturn(new HksQueryGateway.QueryResult(
                List.of(row("different", "Same Display")), false, List.of()));
        new HksWorkplaceVerificationService(mappings, gateway).verify(mappingId, "111");
        verify(mappings).recordRemoteVerification(mappingId, false, null);
    }

    private static HksQueryGateway.QueryRow row(String id, String name) {
        return new HksQueryGateway.QueryRow(id, Map.of(
                "Id", HksQueryGateway.QueryValue.text(id),
                "DepoAdi", HksQueryGateway.QueryValue.text(name),
                "SubeAdi", HksQueryGateway.QueryValue.text(name)));
    }
}
