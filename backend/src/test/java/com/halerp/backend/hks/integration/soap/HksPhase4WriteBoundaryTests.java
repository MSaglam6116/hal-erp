package com.halerp.backend.hks.integration.soap;

import com.halerp.backend.hks.domain.*;
import com.halerp.backend.hks.integration.contract.*;
import com.halerp.backend.hks.integration.security.HksCredentialVault;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class HksPhase4WriteBoundaryTests {
    private static final String SOAP = "http://schemas.xmlsoap.org/soap/envelope/";
    private static final String CONTRACT = "http://www.gtb.gov.tr//WebServices";
    private static final String MODEL = "http://schemas.datacontract.org/2004/07/GTB.HKS.Bildirim.ServiceContract";

    @Test void writeAllowlistContainsOnlyKaydetAndReadAllowlistStillHasTwentyThree() {
        HksWriteOperationGuard write = new HksWriteOperationGuard();
        HksOperationGuard read = new HksOperationGuard();
        for (HksOperation operation : HksOperation.values()) {
            if (operation == HksOperation.BILDIRIM_KAYDET) {
                assertThatCode(() -> write.requireAllowed(operation)).doesNotThrowAnyException();
                assertThatThrownBy(() -> read.requireAllowed(operation)).isInstanceOf(HksOperationBlockedException.class);
            } else {
                assertThatThrownBy(() -> write.requireAllowed(operation)).isInstanceOf(HksOperationBlockedException.class);
                assertThatCode(() -> read.requireAllowed(operation)).doesNotThrowAnyException();
            }
        }
        assertThat(HksOperation.values()).hasSize(24);
        assertThat(read.allowedOperations()).hasSize(23);
    }

    @Test void killSwitchAndReadOnlyAccountPreventAnyNetworkAttempt() {
        HksTransportProperties transportProperties = new HksTransportProperties();
        transportProperties.setEnabled(true);
        HksWriteProperties writeProperties = new HksWriteProperties();
        AtomicInteger requests = new AtomicInteger();
        HksWriteHttpExchange exchange = (endpoint, action, body, timeout) -> {
            requests.incrementAndGet();
            return new HksTransportResponse(200, new byte[0], Duration.ZERO);
        };
        HksWriteTransport transport = new HksWriteTransport(transportProperties, writeProperties,
                new HksWriteOperationGuard(), exchange);
        assertThatThrownBy(() -> transport.send(HksOperation.BILDIRIM_KAYDET, new byte[0]))
                .isInstanceOfSatisfying(HksWriteException.class,
                        error -> assertThat(error.deliveryCertainty()).isEqualTo(HksDeliveryCertainty.NOT_SENT));
        writeProperties.setDispatchEnabled(true);
        assertThatThrownBy(() -> transport.send(HksOperation.BILDIRIM_TURLERI, new byte[0]))
                .isInstanceOf(HksOperationBlockedException.class);
        HksAccount account = mock(HksAccount.class);
        when(account.isEnabled()).thenReturn(true);
        when(account.getAccountMode()).thenReturn(HksAccountMode.READ_ONLY);
        HksWriteSoapClient client = new HksWriteSoapClient(new HksWriteOperationGuard(),
                mock(HksCredentialVault.class), transport, writeProperties);
        assertThatThrownBy(() -> client.submit(account, null)).isInstanceOfSatisfying(HksWriteException.class,
                error -> assertThat(error.deliveryCertainty()).isEqualTo(HksDeliveryCertainty.NOT_SENT));
        assertThat(requests).hasValue(0);
    }

    @Test void exactlyOneItemAndReviewedWireShape() {
        HksBildirimKaydetRequestMapper mapper = new HksBildirimKaydetRequestMapper();
        HksNotificationPayload payload = payload();
        assertThatThrownBy(() -> mapper.map(List.of())).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> mapper.map(List.of(payload, payload))).isInstanceOf(IllegalArgumentException.class);
        String xml = new String(new HksSoapEnvelopeWriter().write(mapper.map(List.of(payload)),
                new com.halerp.backend.hks.integration.security.HksCredentials("synthetic-user", "synthetic-pass", "synthetic-service")),
                StandardCharsets.UTF_8);
        assertThat(xml).contains("BaseRequestMessageOf_ListOf_BildirimKayitIstek", "BildirimKayitIstek",
                "BildirimMalBilgileri", "MalinMiktari", "492.125", "synthetic-user", "synthetic-service");
        assertThat(xml).contains("http://www.gtb.gov.tr//WebServices", MODEL);
        assertThat(HksOperation.BILDIRIM_KAYDET.soapAction()).isEqualTo(
                "http://www.gtb.gov.tr//WebServices/IBildirimService/BildirimServisBildirimKaydet");
        assertOrdered(xml, "Istek", "Password", "ServicePassword", "UserName");
        assertThat(payload.toString()).doesNotContain("synthetic-identity");
    }

    @Test void responseIsDecimalSafeAndInconclusiveResponseCannotConfirm() {
        HksBildirimKaydetResponseParser parser = new HksBildirimKaydetResponseParser();
        String successful = response("<m:HataKodu>0</m:HataKodu><m:UniqueId>opaque-X</m:UniqueId>"
                + "<m:YeniKunyeNo>90000000001</m:YeniKunyeNo><m:RusumMiktari>0.12345678</m:RusumMiktari>");
        var result = parser.parse(successful.getBytes(StandardCharsets.UTF_8), 200);
        assertThat(result.businessSuccess()).isTrue();
        assertThat(result.externalUniqueId()).isEqualTo("opaque-X");
        assertThat(result.externalKunyeNumber()).isEqualTo("90000000001");
        assertThat(result.remoteRusumAmount()).isEqualByComparingTo(new BigDecimal("0.12345678"));
        assertThatThrownBy(() -> parser.parse(response("<m:UniqueId>opaque-X</m:UniqueId>")
                .getBytes(StandardCharsets.UTF_8), 200)).isInstanceOfSatisfying(HksWriteException.class,
                error -> assertThat(error.deliveryCertainty()).isEqualTo(HksDeliveryCertainty.MAY_HAVE_BEEN_SENT));
        assertThatThrownBy(() -> parser.parse(response("<m:HataKodu>0</m:HataKodu><m:RusumMiktari>NaN</m:RusumMiktari>")
                .getBytes(StandardCharsets.UTF_8), 200)).isInstanceOf(HksWriteException.class);
    }

    @Test void httpServerFailureIsNotSafeToRetry() {
        HksTransportProperties properties = new HksTransportProperties();
        properties.setEnabled(true);
        HksWriteProperties writes = new HksWriteProperties();
        writes.setDispatchEnabled(true);
        HksWriteHttpExchange exchange = (endpoint, action, body, timeout) -> {
            assertThat(action).isEqualTo(HksOperation.BILDIRIM_KAYDET.soapAction());
            return new HksTransportResponse(503, new byte[0], Duration.ZERO);
        };
        HksWriteTransport transport = new HksWriteTransport(properties, writes, new HksWriteOperationGuard(), exchange);
        assertThat(transport.send(HksOperation.BILDIRIM_KAYDET, new byte[0]).statusCode()).isEqualTo(503);
    }
    @Test void unrelatedWriteEnvelopeCannotConfirmOrBecomeSafeToRetry(){
        String valid=response("<m:HataKodu>0</m:HataKodu><m:UniqueId>opaque-X</m:UniqueId><m:YeniKunyeNo>90000000001</m:YeniKunyeNo>");
        for(String invalid:new String[]{valid.replace("s:Envelope","s:Other"),valid.replace(SOAP,"urn:unrelated"),valid.replace("s:Body","s:OtherBody"),valid.replace("</s:Body>","<Other/></s:Body>")}){
            assertThatThrownBy(()->new HksBildirimKaydetResponseParser().parse(invalid.getBytes(StandardCharsets.UTF_8),200))
                .isInstanceOfSatisfying(HksWriteException.class,error->assertThat(error.deliveryCertainty()).isEqualTo(HksDeliveryCertainty.MAY_HAVE_BEEN_SENT));
        }
    }

    private static HksNotificationPayload payload() {
        return new HksNotificationPayload(new HksNotificationPayload.Goods(null, null, null, "11",
                new BigDecimal("492.125"), null, null, "3", null, null, null, null),
                "2", null, new HksNotificationPayload.SecondPerson("Synthetic", null, null, null,
                null, "synthetic-identity", null), null, null, "opaque-X");
    }

    private static String response(String item) {
        return "<s:Envelope xmlns:s=\"" + SOAP + "\"><s:Body><c:BaseResponseMessageOf_ListOf_BildirimKayitCevap xmlns:c=\""
                + CONTRACT + "\"><c:Sonuc><m:BildirimKayitCevap xmlns:m=\"" + MODEL + "\">" + item
                + "</m:BildirimKayitCevap></c:Sonuc></c:BaseResponseMessageOf_ListOf_BildirimKayitCevap></s:Body></s:Envelope>";
    }

    private static void assertOrdered(String value, String... parts) {
        int previous = -1;
        for (String part : parts) {
            int next = value.indexOf(part, previous + 1);
            assertThat(next).as(part).isGreaterThan(previous);
            previous = next;
        }
    }
}
