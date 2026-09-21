package com.halerp.backend.hks.integration.soap;

import com.halerp.backend.hks.integration.contract.HksOperation;
import com.halerp.backend.hks.integration.security.HksCredentials;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.assertj.core.api.Assertions.*;

class HksSoapEnvelopeGoldenTests {
    private final HksSoapRequestFactory requests = new HksSoapRequestFactory();
    private final HksSoapEnvelopeWriter writer = new HksSoapEnvelopeWriter();
    private final HksCredentials credentials = new HksCredentials("wire-user", "wire-password", "wire-service-password");

    @Test void bildirimEnvelopeUsesExactWrapperNamespaceActionAndCredentialOrder() {
        String xml = xml(HksOperation.TOPLU_KUNYE, Map.of("AracPlakaNo", "34ABC1", "BelgeNo", "B-1",
                "BildirimTarihi", "2026-09-21T10:15:00"));
        assertThat(xml).contains("BaseRequestMessageOf_TopluKunyeIstek", "http://www.gtb.gov.tr//WebServices",
                "GTB.HKS.Bildirim.ServiceContract", "<a:AracPlakaNo>34ABC1</a:AracPlakaNo>");
        assertOrdered(xml, "<Istek", "Password", "ServicePassword", "UserName");
        assertThat(HksOperation.TOPLU_KUNYE.soapAction()).isEqualTo(
                "http://www.gtb.gov.tr//WebServices/IBildirimService/BildirimServisTopluKunye");
    }

    @Test void genelEnvelopeUsesExactParentFieldAndSoapAction() {
        String xml = xml(HksOperation.ILCELER, Map.of("IlId", "34"));
        assertThat(xml).contains("BaseRequestMessageOf_IlcelerIstek", "GTB.HKS.Genel.ServiceContract",
                "<a:IlId>34</a:IlId>");
        assertThat(HksOperation.ILCELER.soapAction()).isEqualTo(
                "http://www.gtb.gov.tr//WebServices/IGenelService/GenelServisIlceler");
    }

    @Test void urunEnvelopeUsesExactParentFieldAndSoapAction() {
        String xml = xml(HksOperation.URUN_CINSLERI, Map.of("UrunId", "7"));
        assertThat(xml).contains("BaseRequestMessageOf_UrunCinsleriIstek", "GTB.HKS.Urun.ServiceContract",
                "<a:UrunId>7</a:UrunId>");
        assertThat(HksOperation.URUN_CINSLERI.soapAction()).isEqualTo(
                "http://www.gtb.gov.tr//WebServices/IUrunService/UrunServiceUrunCinsleri");
    }

    @Test void registeredPersonArrayUsesSerializationArraysNamespace() {
        String xml = xml(HksOperation.KAYITLI_KISI, Map.of("TcKimlikVergiNolar", "111,222"));
        assertThat(xml).contains("TcKimlikVergiNolar", "http://schemas.microsoft.com/2003/10/Serialization/Arrays",
                "<b:string>111</b:string>", "<b:string>222</b:string>");
    }

    @Test void credentialObjectNeverPrintsSecrets() {
        assertThat(credentials.toString()).isEqualTo("HksCredentials[REDACTED]").doesNotContain("wire-");
    }

    private String xml(HksOperation operation, Map<String, String> criteria) {
        return new String(writer.write(requests.create(operation, criteria), credentials), StandardCharsets.UTF_8);
    }
    private static void assertOrdered(String value, String... fragments) {
        int last = -1;
        for (String fragment : fragments) {
            int next = value.indexOf(fragment, last + 1);
            assertThat(next).as(fragment).isGreaterThan(last);
            last = next;
        }
    }
}
