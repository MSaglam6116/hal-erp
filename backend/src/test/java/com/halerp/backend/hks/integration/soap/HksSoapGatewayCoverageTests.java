package com.halerp.backend.hks.integration.soap;

import com.halerp.backend.hks.application.port.*;
import com.halerp.backend.hks.domain.HksAccount;
import com.halerp.backend.hks.integration.contract.*;
import com.halerp.backend.hks.persistence.HksAccountRepository;
import com.halerp.backend.shared.security.CurrentUser;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class HksSoapGatewayCoverageTests {
    @Test void truncatedReferenceRowsAndFlagSurviveThePort(){
        Fixture fixture=new Fixture();
        var row=new HksQueryGateway.QueryRow("7",Map.of("Id",HksQueryGateway.QueryValue.text("7")));
        when(fixture.client.invoke(any(),any())).thenReturn(new HksSoapResponse(HksOperation.ILLER,List.of(),"OK","0",null,List.of(row),true,true,"a".repeat(64),100,Duration.ZERO));
        var result=fixture.adapter.fetch(new HksReferenceGateway.ReferenceQuery(fixture.accountId,"ILLER",Map.of()));
        assertThat(result.truncated()).isTrue();assertThat(result.entries()).hasSize(1);assertThat(result.entries().getFirst().externalId()).isEqualTo("7");
    }
    @Test void allFourteenReferenceOperationsAreExecutableThroughReferencePort() {
        Fixture fixture = new Fixture();
        when(fixture.client.invoke(any(), any())).thenAnswer(invocation -> {
            HksSoapRequest request = invocation.getArgument(1);
            Map<String, HksQueryGateway.QueryValue> values = new LinkedHashMap<>();
            if (request.operation() == HksOperation.URUN_MIKTAR_BIRIMLERI) {
                values.put("UrunId", HksQueryGateway.QueryValue.text("7"));
                values.put("MiktarBirimId", HksQueryGateway.QueryValue.text("2"));
            } else values.put("Id", HksQueryGateway.QueryValue.text("7"));
            return response(request.operation(), List.of(new HksQueryGateway.QueryRow("7", values)));
        });
        List<HksOperation> references = Arrays.stream(HksOperation.values())
                .filter(operation -> operation.classification() == HksOperationClassification.REFERENCE).toList();
        for (HksOperation operation : references) {
            Map<String, String> criteria = switch (operation) {
                case ILCELER -> Map.of("IlId", "34");
                case BELDELER -> Map.of("IlceId", "1");
                case URUN_CINSLERI -> Map.of("UrunId", "7");
                default -> Map.of();
            };
            assertThat(fixture.adapter.fetch(new HksReferenceGateway.ReferenceQuery(
                    fixture.accountId, operation.dataset(), criteria)).entries()).hasSize(1);
        }
        verify(fixture.client, times(14)).invoke(any(), any());
    }

    @Test void allNineReadOperationsAreExecutableThroughQueryPortAndWriteIsNot() {
        Fixture fixture = new Fixture();
        when(fixture.client.invoke(any(), any())).thenAnswer(invocation -> {
            HksSoapRequest request = invocation.getArgument(1);
            return response(request.operation(), List.of());
        });
        List<HksOperation> reads = Arrays.stream(HksOperation.values())
                .filter(operation -> operation.classification() == HksOperationClassification.READ).toList();
        for (HksOperation operation : reads) {
            Map<String, String> criteria = switch (operation) {
                case KAYITLI_KISI -> Map.of("TcKimlikVergiNolar", "111");
                case REFERANS_KUNYELER, BILDIRIMCININ_YAPTIGI, BILDIRIMCIYE_YAPILAN -> Map.of("KunyeNo", "123");
                case TOPLU_KUNYE -> Map.of("BelgeNo", "B", "BildirimTarihi", "2026-09-21T00:00:00");
                case BILDIRIM_ETIKET -> Map.of("BildirimTarihi", "2026-09-21T00:00:00");
                case HAL_ICI_ISYERI, DEPOLAR, SUBELER -> Map.of("TcKimlikVergiNo", "111");
                default -> throw new AssertionError(operation);
            };
            assertThat(fixture.adapter.query(new HksQueryGateway.QueryRequest(
                    fixture.accountId, operation.operationName(), criteria)).rows()).isEmpty();
        }
        assertThatThrownBy(() -> fixture.adapter.query(new HksQueryGateway.QueryRequest(
                fixture.accountId, HksOperation.BILDIRIM_KAYDET.operationName(), Map.of())))
                .isInstanceOf(IllegalArgumentException.class);
        verify(fixture.client, times(9)).invoke(any(), any());
    }

    private static HksSoapResponse response(HksOperation operation, List<HksQueryGateway.QueryRow> rows) {
        return new HksSoapResponse(operation, List.of(), "OK", "0", null, rows, true,
                false, "a".repeat(64), 100, Duration.ofMillis(1));
    }
    private static final class Fixture {
        final UUID organizationId = UUID.randomUUID(), accountId = UUID.randomUUID();
        final HksAccountRepository repository = mock(HksAccountRepository.class);
        final CurrentUser current = mock(CurrentUser.class);
        final HksReadOnlySoapClient client = mock(HksReadOnlySoapClient.class);
        final HksSoapGatewayAdapter adapter;
        Fixture() {
            HksAccount account = mock(HksAccount.class);
            when(current.organizationId()).thenReturn(organizationId);
            when(repository.findByIdAndOrganizationId(accountId, organizationId)).thenReturn(Optional.of(account));
            adapter = new HksSoapGatewayAdapter(repository, current, client);
        }
    }
}
