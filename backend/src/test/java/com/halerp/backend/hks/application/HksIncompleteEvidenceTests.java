package com.halerp.backend.hks.application;

import com.halerp.backend.hks.application.port.*;
import com.halerp.backend.hks.integration.soap.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class HksIncompleteEvidenceTests {
    @Test void truncatedWorkplaceResultCannotRecordAbsenceOrPresence(){
        var mappings=mock(HksWorkplaceMappingService.class);var gateway=mock(HksQueryGateway.class);
        UUID id=UUID.randomUUID(),account=UUID.randomUUID();
        when(mappings.verificationTarget(id)).thenReturn(new HksWorkplaceMappingService.VerificationTarget(id,account,"DEPO","7","Synthetic"));
        for(var rows:List.of(List.<HksQueryGateway.QueryRow>of(),List.of(new HksQueryGateway.QueryRow("7",Map.of("Id",HksQueryGateway.QueryValue.text("7")))))){
            when(gateway.query(any())).thenReturn(new HksQueryGateway.QueryResult(rows,true,List.of()));
            assertThatThrownBy(()->new HksWorkplaceVerificationService(mappings,gateway).verify(id,"synthetic"))
                    .isInstanceOfSatisfying(HksIntegrationException.class,e->assertThat(e.category()).isEqualTo(HksFailureCategory.DATA_QUALITY_ERROR));
        }
        verify(mappings,never()).recordRemoteVerification(any(),anyBoolean(),any());
    }
}
