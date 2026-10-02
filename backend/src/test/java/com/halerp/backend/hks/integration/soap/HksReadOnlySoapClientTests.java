package com.halerp.backend.hks.integration.soap;

import com.halerp.backend.hks.domain.HksAccount;
import com.halerp.backend.hks.integration.contract.*;
import com.halerp.backend.hks.integration.security.*;
import com.halerp.backend.organization.domain.Organization;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class HksReadOnlySoapClientTests {
    @Test void decryptsCredentialsOnlyForEnvelopeAndReturnsSanitizedEvidenceMetadata() {
        HksCredentialVault vault = vault();
        HksAccount account = account(vault);
        HksTransportProperties properties = new HksTransportProperties();
        properties.setEnabled(true);
        AtomicReference<String> requestBody = new AtomicReference<>();
        HksHttpExchange exchange = (endpoint, action, body, timeout) -> {
            requestBody.set(new String(body, StandardCharsets.UTF_8));
            return new HksTransportResponse(200, successResponse(), Duration.ofMillis(12));
        };
        HksOperationGuard guard = new HksOperationGuard();
        HksReadOnlySoapClient client = new HksReadOnlySoapClient(guard, vault,
                new HksReadOnlyTransport(properties, guard, exchange), properties);

        HksSoapResponse response = client.invoke(account,
                new HksSoapRequest(HksOperation.BILDIRIM_TURLERI, List.of()));

        assertThat(requestBody.get()).contains("<Password>client-password</Password>",
                "<ServicePassword>client-service</ServicePassword>", "<UserName>client-user</UserName>");
        assertThat(response.sanitizedResponseSha256()).hasSize(64);
        assertThat(response.toString()).doesNotContain("client-password", "client-service", "client-user");
    }

    @Test void readWriteAccountRetainsReadAccessForPhaseFourReconciliation() {
        HksCredentialVault vault = vault();
        HksAccount account = account(vault);
        account.changeMode(com.halerp.backend.hks.domain.HksAccountMode.READ_WRITE);
        HksTransportProperties properties = new HksTransportProperties(); properties.setEnabled(true);
        AtomicInteger networkCount = new AtomicInteger();
        HksHttpExchange exchange = (endpoint, action, body, timeout) -> {
            networkCount.incrementAndGet(); return new HksTransportResponse(200, successResponse(), Duration.ZERO);
        };
        HksOperationGuard guard = new HksOperationGuard();
        HksReadOnlySoapClient client = new HksReadOnlySoapClient(guard, vault,
                new HksReadOnlyTransport(properties, guard, exchange), properties);
        HksSoapResponse response = client.invoke(account,
                new HksSoapRequest(HksOperation.BILDIRIM_TURLERI, List.of()));
        assertThat(response.operation()).isEqualTo(HksOperation.BILDIRIM_TURLERI);
        assertThat(networkCount).hasValue(1);
    }

    @Test void normalizesHttpAuthenticationAndServerErrorsWithoutBodyLeakage() {
        for (int status : new int[]{400, 401, 403, 500}) {
            HksCredentialVault vault = vault();
            HksAccount account = account(vault);
            HksTransportProperties properties = new HksTransportProperties(); properties.setEnabled(true);
            HksHttpExchange exchange = (endpoint, action, body, timeout) -> new HksTransportResponse(status,
                    "private-response-body".getBytes(StandardCharsets.UTF_8), Duration.ZERO);
            HksOperationGuard guard = new HksOperationGuard();
            HksReadOnlySoapClient client = new HksReadOnlySoapClient(guard, vault,
                    new HksReadOnlyTransport(properties, guard, exchange), properties);
            assertThatThrownBy(() -> client.invoke(account, new HksSoapRequest(HksOperation.ILLER, List.of())))
                    .isInstanceOfSatisfying(HksIntegrationException.class, exception -> {
                        assertThat(exception.category()).isEqualTo(status == 401 || status == 403
                                ? HksFailureCategory.AUTHENTICATION_FAILURE : HksFailureCategory.HTTP_ERROR);
                        assertThat(exception.getMessage()).doesNotContain("private-response-body");
                    });
        }
    }

    private static HksAccount account(HksCredentialVault vault) {
        Organization organization = mock(Organization.class);
        when(organization.getId()).thenReturn(java.util.UUID.randomUUID());
        HksAccount account = new HksAccount(organization, "Read account", null,
                vault.seal(new HksCredentials("client-user", "client-password", "client-service")), Instant.now());
        account.setEnabled(true);
        return account;
    }
    private static HksCredentialVault vault() {
        byte[] key = "0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.US_ASCII);
        HksKeyProvider provider = new HksKeyProvider() {
            @Override public HksKeyMaterial activeKey() { return new HksKeyMaterial(7, key); }
            @Override public HksKeyMaterial keyForVersion(int version) { return new HksKeyMaterial(version, key); }
        };
        return new HksCredentialVault(new AesGcmSecretCipher(provider));
    }
    private static byte[] successResponse() {
        return ("<s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\" "
                + "xmlns:w=\"http://www.gtb.gov.tr//WebServices\" xmlns:r=\"urn:r\">"
                + "<s:Body><w:BaseResponseMessageOf_BildirimTurleriCevap><w:HataKodlari/><w:IslemKodu>OK</w:IslemKodu><w:Sonuc>"
                + "<r:HataKodu>0</r:HataKodu><r:BildirimTurleri/></w:Sonuc></w:BaseResponseMessageOf_BildirimTurleriCevap></s:Body></s:Envelope>")
                .getBytes(StandardCharsets.UTF_8);
    }
}
