package com.halerp.backend.hks.integration.soap;

import com.halerp.backend.hks.application.port.HksQueryGateway;
import com.halerp.backend.hks.integration.contract.HksOperation;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

import static org.assertj.core.api.Assertions.*;

class HksSoapResponseParserTests {
    private final HksSoapResponseParser parser = new HksSoapResponseParser(100);

    @Test void preservesMissingNilEmptyZeroFalseAndDecimalLexicalValues() {
        String row = """
                <m:UrunCinsiDTO>
                  <m:Id>0</m:Id><m:Ithalmi>false</m:Ithalmi>
                  <m:UrunCinsiAdi i:nil="true"/><m:UrunId>0</m:UrunId><m:UrunKodu></m:UrunKodu>
                </m:UrunCinsiDTO>
                """;
        HksSoapResponse response = parser.parse(HksOperation.URUN_CINSLERI,
                response("UrunCinsleri", row).getBytes(StandardCharsets.UTF_8), Duration.ofMillis(7));
        var values = response.rows().getFirst().values();
        assertThat(values.get("Id").lexicalValue()).isEqualTo("0");
        assertThat(values.get("Ithalmi").lexicalValue()).isEqualTo("false");
        assertThat(values).doesNotContainKey("UretimSekliId");
        assertThat(values.get("UrunCinsiAdi").presence()).isEqualTo(HksQueryGateway.ValuePresence.NIL);
        assertThat(values.get("UrunKodu").lexicalValue()).isEmpty();
    }

    @Test void mapsDoubleLexicalToExactBigDecimalAndKunyeLongToOpaqueString() {
        String row = """
                <m:TopluKunyeDTO><m:KayitTarihi>2026-09-21T10:15:30</m:KayitTarihi>
                  <m:MalinKunyeNo>001234567890</m:MalinKunyeNo><m:MalinMiktar>492.1250</m:MalinMiktar>
                </m:TopluKunyeDTO>
                """;
        HksSoapResponse response = parser.parse(HksOperation.TOPLU_KUNYE,
                response("Kunyeler", row).getBytes(StandardCharsets.UTF_8), Duration.ZERO);
        var values = response.rows().getFirst().values();
        assertThat(values.get("MalinKunyeNo").lexicalValue()).isEqualTo("001234567890");
        assertThat(values.get("MalinMiktar").decimalValue()).isEqualByComparingTo(new BigDecimal("492.1250"));
        assertThat(values.get("MalinMiktar").lexicalValue()).isEqualTo("492.1250");
        assertThat(values.get("KayitTarihi").lexicalValue()).isEqualTo("2026-09-21T10:15:30");
    }

    @Test void uniqueIdRemainsOpaqueAndIsNotParsedAsUuid() {
        String row = "<m:BildirimSorguDTO><m:UniqueId>not-a-uuid / opaque</m:UniqueId></m:BildirimSorguDTO>";
        HksSoapResponse response = parser.parse(HksOperation.BILDIRIMCININ_YAPTIGI,
                response("Bildirimler", row).getBytes(StandardCharsets.UTF_8), Duration.ZERO);
        assertThat(response.rows().getFirst().externalIdentity()).isEqualTo("not-a-uuid / opaque");
    }

    @Test void rejectsNonFiniteAndMalformedDecimals() {
        for (String value : new String[]{"NaN", "INF", "-Infinity", "one"}) {
            String row = "<m:TopluKunyeDTO><m:MalinMiktar>" + value + "</m:MalinMiktar></m:TopluKunyeDTO>";
            assertThatThrownBy(() -> parser.parse(HksOperation.TOPLU_KUNYE,
                    response("Kunyeler", row).getBytes(StandardCharsets.UTF_8), Duration.ZERO))
                    .isInstanceOfSatisfying(HksIntegrationException.class,
                            exception -> assertThat(exception.category()).isEqualTo(HksFailureCategory.DATA_QUALITY_ERROR));
        }
    }

    @Test void distinguishesNilCollectionFromPresentEmptyCollection() {
        String nil = responseRaw("<r:Kunyeler i:nil=\"true\"/>");
        HksSoapResponse nilResponse = parser.parse(HksOperation.TOPLU_KUNYE,
                nil.getBytes(StandardCharsets.UTF_8), Duration.ZERO);
        HksSoapResponse emptyResponse = parser.parse(HksOperation.TOPLU_KUNYE,
                response("Kunyeler", "").getBytes(StandardCharsets.UTF_8), Duration.ZERO);
        assertThat(nilResponse.resultCollectionPresent()).isFalse();
        assertThat(emptyResponse.resultCollectionPresent()).isTrue();
        assertThat(emptyResponse.rows()).isEmpty();
    }

    @Test void rejectsNilCollectionEntryAndUnexpectedField() {
        assertDataQuality(response("Kunyeler", "<m:TopluKunyeDTO i:nil=\"true\"/>"));
        assertDataQuality(response("Kunyeler", "<m:TopluKunyeDTO><m:Unexpected>1</m:Unexpected></m:TopluKunyeDTO>"));
    }

    @Test void normalizesEnvelopeAndNestedBusinessErrors() {
        String envelopeError = envelope("<w:HataKodlari><a:ErrorModel><a:HataKodu>E-17</a:HataKodu>"
                + "<a:Mesaj>private detail</a:Mesaj></a:ErrorModel></w:HataKodlari><w:IslemKodu>R</w:IslemKodu>"
                + "<w:Sonuc><r:HataKodu>0</r:HataKodu></w:Sonuc>");
        assertCategory(envelopeError, HksFailureCategory.TRANSPORT_SUCCESS_BUSINESS_ERROR, "E-17");
        String itemError = envelope("<w:HataKodlari/><w:IslemKodu>R</w:IslemKodu>"
                + "<w:Sonuc><r:HataKodu>42</r:HataKodu><r:Mesaj>private remote detail</r:Mesaj></w:Sonuc>");
        assertCategory(itemError, HksFailureCategory.TRANSPORT_SUCCESS_BUSINESS_ERROR, "42");
    }

    @Test void normalizesSoapFaultWithoutLeakingFaultDetail() {
        String xml = """
                <s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/">
                  <s:Body><s:Fault><faultcode>s:Server</faultcode><faultstring>secret remote detail</faultstring></s:Fault></s:Body>
                </s:Envelope>
                """;
        assertThatThrownBy(() -> parser.parse(HksOperation.ILLER, xml.getBytes(StandardCharsets.UTF_8), Duration.ZERO))
                .isInstanceOfSatisfying(HksIntegrationException.class, exception -> {
                    assertThat(exception.category()).isEqualTo(HksFailureCategory.SOAP_FAULT);
                    assertThat(exception.getMessage()).doesNotContain("secret");
                });
    }

    @Test void rejectsDoctypeMalformedXmlAndMissingResult() {
        String xxe = "<!DOCTYPE x [<!ENTITY e SYSTEM \"file:///etc/passwd\">]><x>&e;</x>";
        assertMalformed(xxe);
        assertMalformed("<not-closed>");
        assertCategory(envelope("<w:HataKodlari/><w:IslemKodu>R</w:IslemKodu>"),
                HksFailureCategory.DATA_QUALITY_ERROR, null);
    }

    @Test void preservesTurkishUnicodeAndTruncatesAtConfiguredBound() {
        HksSoapResponseParser oneItem = new HksSoapResponseParser(1);
        String rows = "<m:IlDTO><m:Id>34</m:Id><m:IlAdi>İstanbul</m:IlAdi></m:IlDTO>"
                + "<m:IlDTO><m:Id>6</m:Id><m:IlAdi>Ankara</m:IlAdi></m:IlDTO>";
        HksSoapResponse response = oneItem.parse(HksOperation.ILLER,
                response("Iller", rows).getBytes(StandardCharsets.UTF_8), Duration.ZERO);
        assertThat(response.rows()).hasSize(1);
        assertThat(response.rows().getFirst().values().get("IlAdi").lexicalValue()).isEqualTo("İstanbul");
        assertThat(response.truncated()).isTrue();
        assertThat(response.sanitizedResponseSha256()).hasSize(64);
    }

    private void assertDataQuality(String xml) {
        assertThatThrownBy(() -> parser.parse(HksOperation.TOPLU_KUNYE,
                xml.getBytes(StandardCharsets.UTF_8), Duration.ZERO))
                .isInstanceOfSatisfying(HksIntegrationException.class,
                        exception -> assertThat(exception.category()).isEqualTo(HksFailureCategory.DATA_QUALITY_ERROR));
    }
    private void assertMalformed(String xml) {
        assertThatThrownBy(() -> parser.parse(HksOperation.ILLER, xml.getBytes(StandardCharsets.UTF_8), Duration.ZERO))
                .isInstanceOfSatisfying(HksIntegrationException.class,
                        exception -> assertThat(exception.category()).isEqualTo(HksFailureCategory.MALFORMED_RESPONSE));
    }
    private void assertCategory(String xml, HksFailureCategory category, String code) {
        assertThatThrownBy(() -> parser.parse(HksOperation.ILLER, xml.getBytes(StandardCharsets.UTF_8), Duration.ZERO))
                .isInstanceOfSatisfying(HksIntegrationException.class, exception -> {
                    assertThat(exception.category()).isEqualTo(category);
                    if (code != null) assertThat(exception.remoteCodes()).contains(code);
                });
    }
    private static String response(String collection, String rows) {
        return responseRaw(switch(collection){case "UrunCinsleri" -> HksOperation.URUN_CINSLERI; case "Bildirimler" -> HksOperation.BILDIRIMCININ_YAPTIGI; case "Kunyeler" -> HksOperation.TOPLU_KUNYE; default -> HksOperation.ILLER;}, "<r:" + collection + ">" + rows + "</r:" + collection + ">");
    }
    private static String responseRaw(String collection) {
        return responseRaw(HksOperation.TOPLU_KUNYE, collection);
    }
    @Test void rejectsUnrelatedEnvelopeBodyWrapperOperationAndDuplicatePayload(){
        String valid=response("Iller","<m:IlDTO><m:Id>34</m:Id></m:IlDTO>");
        for(String invalid:new String[]{
                valid.replace("s:Envelope","s:Other"),
                valid.replace("http://schemas.xmlsoap.org/soap/envelope/","urn:unrelated"),
                valid.replace("s:Body","s:MissingBody"),
                valid.replace("BaseResponseMessageOf_IllerCevap","Unrelated"),
                valid.replace("BaseResponseMessageOf_IllerCevap","BaseResponseMessageOf_UrunlerCevap"),
                valid.replace("http://www.gtb.gov.tr//WebServices","urn:unrelated"),
                valid.replace("</s:Body>","<w:Other/></s:Body>"),
                valid.replace("</w:Sonuc>","</w:Sonuc><w:Sonuc/>"),
                valid.replace("w:Sonuc","r:Sonuc")}) assertMalformed(invalid);
        assertThat(parser.parse(HksOperation.ILLER,valid.getBytes(StandardCharsets.UTF_8),Duration.ZERO).rows()).hasSize(1);
    }
    private static String responseRaw(HksOperation operation, String collection) {
        return envelope(operation, "<w:HataKodlari/><w:IslemKodu>OK</w:IslemKodu><w:Sonuc>"
                + "<r:HataKodu>0</r:HataKodu><r:Mesaj i:nil=\"true\"/>" + collection + "</w:Sonuc>");
    }
    private static String envelope(String content) { return envelope(HksOperation.ILLER, content); }
    private static String envelope(HksOperation operation, String content) {
        return "<s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\" "
                + "xmlns:w=\"http://www.gtb.gov.tr//WebServices\" xmlns:r=\"urn:result\" "
                + "xmlns:m=\"urn:model\" xmlns:a=\"urn:array\" xmlns:i=\"http://www.w3.org/2001/XMLSchema-instance\">"
                + "<s:Body><w:" + operation.responseWrapper() + ">" + content + "</w:" + operation.responseWrapper() + "></s:Body></s:Envelope>";
    }
}
