package com.halerp.backend.einvoice.integration.soap;

import org.junit.jupiter.api.Test;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.assertj.core.api.Assertions.*;

class IzibizSoapResponseParserTests {
    private static final String UUID = "b3f1c2f0-1111-2222-3333-444455556666";
    private final IzibizSoapResponseParser parser = new IzibizSoapResponseParser();

    @Test void parsesLoginSessionId() {
        String xml = envelope("""
                <LoginResponse xmlns="http://schemas.i2i.com/ei/wsdl">
                    <SESSION_ID>abc123</SESSION_ID>
                </LoginResponse>""");
        assertThat(parser.parseLogin(bytes(xml)).sessionId()).isEqualTo("abc123");
    }

    @Test void loginErrorTypeBecomesBusinessError() {
        String xml = envelope("""
                <LoginResponse xmlns="http://schemas.i2i.com/ei/wsdl">
                    <ERROR_TYPE><ERROR_CODE>401</ERROR_CODE><ERROR_SHORT_DES>Invalid credentials</ERROR_SHORT_DES></ERROR_TYPE>
                </LoginResponse>""");
        assertThatThrownBy(() -> parser.parseLogin(bytes(xml)))
                .isInstanceOfSatisfying(IzibizIntegrationException.class, exception -> {
                    assertThat(exception.category()).isEqualTo(IzibizFailureCategory.BUSINESS_ERROR);
                    assertThat(exception.remoteErrorCode()).isEqualTo("401");
                    assertThat(exception.getMessage()).isEqualTo("Invalid credentials");
                });
    }

    @Test void soapFaultIsSurfacedDistinctlyFromBusinessError() {
        String xml = """
                <soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/">
                  <soapenv:Body>
                    <soapenv:Fault><faultcode>soapenv:Server</faultcode><faultstring>boom</faultstring></soapenv:Fault>
                  </soapenv:Body>
                </soapenv:Envelope>""";
        assertThatThrownBy(() -> parser.parseLogin(bytes(xml)))
                .isInstanceOfSatisfying(IzibizIntegrationException.class, exception ->
                        assertThat(exception.category()).isEqualTo(IzibizFailureCategory.SOAP_FAULT));
    }

    @Test void parsesSendInvoiceId() {
        String xml = envelope("""
                <SendInvoiceResponse xmlns="http://schemas.i2i.com/ei/wsdl">
                    <INVOICE_ID>IZI2026000000001</INVOICE_ID>
                </SendInvoiceResponse>""");
        assertThat(parser.parseSendInvoice(bytes(xml)).invoiceId()).isEqualTo("IZI2026000000001");
    }

    @Test void parsesInvoiceStatusFieldsAndAttributes() {
        String xml = envelope("""
                <GetInvoiceStatusResponse xmlns="http://schemas.i2i.com/ei/wsdl">
                    <INVOICE_STATUS ID="IZI2026000000001" UUID="b3f1c2f0-1111-2222-3333-444455556666">
                        <STATUS>BASARILI</STATUS>
                        <STATUS_DESCRIPTION>Basariyla islendi</STATUS_DESCRIPTION>
                        <GIB_STATUS_CODE>1300</GIB_STATUS_CODE>
                        <GIB_STATUS_DESCRIPTION>BASARIYLA TAMAMLANDI</GIB_STATUS_DESCRIPTION>
                        <DIRECTION>OUT</DIRECTION>
                    </INVOICE_STATUS>
                </GetInvoiceStatusResponse>""");
        IzibizInvoiceStatusResult result = parser.parseGetInvoiceStatus(bytes(xml));
        assertThat(result.id()).isEqualTo("IZI2026000000001");
        assertThat(result.uuid()).isEqualTo("b3f1c2f0-1111-2222-3333-444455556666");
        assertThat(result.gibStatusCode()).isEqualTo("1300");
        assertThat(result.direction()).isEqualTo("OUT");
    }

    @Test void parsesGetInvoiceEntriesWithHeaderAndContent() {
        String contentBase64 = Base64.getEncoder().encodeToString("<Invoice/>".getBytes(StandardCharsets.UTF_8));
        String xml = envelope("""
                <GetInvoiceResponse xmlns="http://schemas.i2i.com/ei/wsdl">
                    <INVOICE ID="IZI2026000000001" UUID="%s">
                        <HEADER><STATUS>BASARILI</STATUS><GIB_STATUS_CODE>1300</GIB_STATUS_CODE></HEADER>
                        <CONTENT>%s</CONTENT>
                    </INVOICE>
                </GetInvoiceResponse>""".formatted(UUID, contentBase64));
        var entries = parser.parseGetInvoice(bytes(xml)).invoices();
        assertThat(entries).hasSize(1);
        assertThat(entries.getFirst().id()).isEqualTo("IZI2026000000001");
        assertThat(entries.getFirst().gibStatusCode()).isEqualTo("1300");
        assertThat(entries.getFirst().contentBase64()).isEqualTo(contentBase64);
    }

    @Test void checkUserReturnsUnregisteredWhenNoUserElementComesBack() {
        String xml = envelope("<CheckUserResponse xmlns=\"http://schemas.i2i.com/ei/wsdl\"></CheckUserResponse>");
        IzibizCheckUserResult result = parser.parseCheckUser(bytes(xml));
        assertThat(result.registered()).isFalse();
        assertThat(result.alias()).isNull();
    }

    @Test void checkUserReturnsTheRegisteredAliasAndTitle() {
        String xml = envelope("""
                <CheckUserResponse xmlns="http://schemas.i2i.com/ei/wsdl">
                    <USER><IDENTIFIER>1234567890</IDENTIFIER><ALIAS>urn:mail:mukellef@izibiz.com.tr</ALIAS><TITLE>ACME A.S.</TITLE></USER>
                </CheckUserResponse>""");
        IzibizCheckUserResult result = parser.parseCheckUser(bytes(xml));
        assertThat(result.registered()).isTrue();
        assertThat(result.identifier()).isEqualTo("1234567890");
        assertThat(result.alias()).isEqualTo("urn:mail:mukellef@izibiz.com.tr");
        assertThat(result.title()).isEqualTo("ACME A.S.");
    }

    @Test void parsesArchiveInvoiceExtendedIdAndWebKey() {
        String xml = envelope("""
                <ArchiveInvoiceExtendedResponse xmlns="http://schemas.i2i.com/ei/wsdl/archive">
                    <INVOICE_ID>EAR2026000000001</INVOICE_ID>
                    <WEB_KEY>abc-web-key</WEB_KEY>
                </ArchiveInvoiceExtendedResponse>""");
        IzibizArchiveSendResult result = parser.parseArchiveInvoiceExtended(bytes(xml));
        assertThat(result.invoiceId()).isEqualTo("EAR2026000000001");
        assertThat(result.webKey()).isEqualTo("abc-web-key");
    }

    @Test void parsesGetEArchiveInvoiceStatusHeaderFields() {
        String xml = envelope("""
                <GetEArchiveInvoiceStatusResponse xmlns="http://schemas.i2i.com/ei/wsdl/archive">
                    <INVOICE><HEADER>
                        <INVOICE_ID>EAR2026000000001</INVOICE_ID><UUID>%s</UUID>
                        <STATUS>BASARILI</STATUS><STATUS_DESC>Tamamlandi</STATUS_DESC>
                        <EMAIL_STATUS>SENT</EMAIL_STATUS><EMAIL_STATUS_DESC>Gonderildi</EMAIL_STATUS_DESC>
                        <WEB_KEY>abc-web-key</WEB_KEY>
                    </HEADER></INVOICE>
                </GetEArchiveInvoiceStatusResponse>""".formatted(UUID));
        IzibizArchiveStatusResult result = parser.parseGetEArchiveInvoiceStatus(bytes(xml));
        assertThat(result.invoiceId()).isEqualTo("EAR2026000000001");
        assertThat(result.status()).isEqualTo("BASARILI");
        assertThat(result.emailStatus()).isEqualTo("SENT");
        assertThat(result.webKey()).isEqualTo("abc-web-key");
    }

    @Test void cancelEArchiveInvoiceJustRejectsOnErrorTypeAndOtherwiseReturnsSilently() {
        String ok = envelope("<CancelEArchiveInvoiceResponse xmlns=\"http://schemas.i2i.com/ei/wsdl/archive\"></CancelEArchiveInvoiceResponse>");
        parser.parseCancelEArchiveInvoice(bytes(ok));

        String failed = envelope("""
                <CancelEArchiveInvoiceResponse xmlns="http://schemas.i2i.com/ei/wsdl/archive">
                    <ERROR_TYPE><ERROR_CODE>500</ERROR_CODE><ERROR_SHORT_DES>already cancelled</ERROR_SHORT_DES></ERROR_TYPE>
                </CancelEArchiveInvoiceResponse>""");
        assertThatThrownBy(() -> parser.parseCancelEArchiveInvoice(bytes(failed)))
                .isInstanceOfSatisfying(IzibizIntegrationException.class, exception ->
                        assertThat(exception.category()).isEqualTo(IzibizFailureCategory.BUSINESS_ERROR));
    }

    @Test void wrongOperationWrapperCannotBecomeANegativeTaxpayerResult() {
        String xml = envelope("<SendInvoiceResponse xmlns=\"http://schemas.i2i.com/ei/wsdl\"></SendInvoiceResponse>");

        assertMalformed(() -> parser.parseCheckUser(bytes(xml)), "CheckUserResponse");
    }

    @Test void wrongOperationNamespaceIsRejected() {
        String xml = envelope("<CheckUserResponse xmlns=\"urn:unrelated\"></CheckUserResponse>");

        assertMalformed(() -> parser.parseCheckUser(bytes(xml)), "CheckUserResponse");
    }

    @Test void missingResponseWrapperIsRejected() {
        assertMalformed(() -> parser.parseSendInvoice(bytes(envelope(""))), "wrapper");
    }

    @Test void successLookingSendWrapperWithoutInvoiceIdentityIsRejected() {
        String xml = envelope("""
                <SendInvoiceResponse xmlns="http://schemas.i2i.com/ei/wsdl">
                    <SUCCESS>true</SUCCESS>
                </SendInvoiceResponse>""");

        assertMalformed(() -> parser.parseSendInvoice(bytes(xml)), "invoice ID");
    }

    @Test void blankOrMalformedSendInvoiceIdentifierIsRejected() {
        String blank = envelope("""
                <SendInvoiceResponse xmlns="http://schemas.i2i.com/ei/wsdl"><INVOICE_ID> </INVOICE_ID></SendInvoiceResponse>""");
        String malformed = envelope("""
                <SendInvoiceResponse xmlns="http://schemas.i2i.com/ei/wsdl"><INVOICE_ID>bad</INVOICE_ID></SendInvoiceResponse>""");

        assertMalformed(() -> parser.parseSendInvoice(bytes(blank)), "invoice ID");
        assertMalformed(() -> parser.parseSendInvoice(bytes(malformed)), "invoice ID");
    }

    @Test void archiveSendRequiresBothIdentityAndWebKeyEvidence() {
        String missingWebKey = envelope("""
                <ArchiveInvoiceExtendedResponse xmlns="http://schemas.i2i.com/ei/wsdl/archive">
                    <INVOICE_ID>EAR2026000000001</INVOICE_ID>
                </ArchiveInvoiceExtendedResponse>""");

        assertMalformed(() -> parser.parseArchiveInvoiceExtended(bytes(missingWebKey)), "web key");
    }

    @Test void incompleteRegisteredTaxpayerEvidenceFailsClosed() {
        String missingIdentifier = envelope("""
                <CheckUserResponse xmlns="http://schemas.i2i.com/ei/wsdl">
                    <USER><ALIAS>urn:mail:mukellef@izibiz.com.tr</ALIAS></USER>
                </CheckUserResponse>""");
        String missingAlias = envelope("""
                <CheckUserResponse xmlns="http://schemas.i2i.com/ei/wsdl">
                    <USER><IDENTIFIER>1234567890</IDENTIFIER></USER>
                </CheckUserResponse>""");

        assertMalformed(() -> parser.parseCheckUser(bytes(missingIdentifier)), "taxpayer identifier");
        assertMalformed(() -> parser.parseCheckUser(bytes(missingAlias)), "taxpayer alias");
    }

    @Test void statusAndInvoiceQueriesRequireNestedResultEvidence() {
        String status = envelope("""
                <GetInvoiceStatusResponse xmlns="http://schemas.i2i.com/ei/wsdl"></GetInvoiceStatusResponse>""");
        String invoice = envelope("""
                <GetInvoiceResponse xmlns="http://schemas.i2i.com/ei/wsdl"></GetInvoiceResponse>""");
        String archive = envelope("""
                <GetEArchiveInvoiceStatusResponse xmlns="http://schemas.i2i.com/ei/wsdl/archive"></GetEArchiveInvoiceStatusResponse>""");

        assertMalformed(() -> parser.parseGetInvoiceStatus(bytes(status)), "invoice status");
        assertMalformed(() -> parser.parseGetInvoice(bytes(invoice)), "INVOICE");
        assertMalformed(() -> parser.parseGetEArchiveInvoiceStatus(bytes(archive)), "archive invoice");
    }

    @Test void providerRejectionDiagnosticsAreBoundedAndMarkupIsNotPropagated() {
        String longDescription = "A".repeat(500);
        String bounded = envelope("""
                <SendInvoiceResponse xmlns="http://schemas.i2i.com/ei/wsdl">
                    <ERROR_TYPE><ERROR_CODE>REJECTED</ERROR_CODE><ERROR_SHORT_DES>%s</ERROR_SHORT_DES></ERROR_TYPE>
                </SendInvoiceResponse>""".formatted(longDescription));
        String markup = envelope("""
                <SendInvoiceResponse xmlns="http://schemas.i2i.com/ei/wsdl">
                    <ERROR_TYPE><ERROR_SHORT_DES>&lt;secret&gt;raw xml&lt;/secret&gt;</ERROR_SHORT_DES></ERROR_TYPE>
                </SendInvoiceResponse>""");

        assertThatThrownBy(() -> parser.parseSendInvoice(bytes(bounded)))
                .isInstanceOfSatisfying(IzibizIntegrationException.class, exception -> {
                    assertThat(exception.category()).isEqualTo(IzibizFailureCategory.BUSINESS_ERROR);
                    assertThat(exception.getMessage()).hasSize(300);
                });
        assertThatThrownBy(() -> parser.parseSendInvoice(bytes(markup)))
                .isInstanceOfSatisfying(IzibizIntegrationException.class, exception ->
                        assertThat(exception.getMessage())
                                .isEqualTo("Izibiz rejected the request")
                                .doesNotContain("secret", "xml"));
    }

    @Test void cancellationRequiresItsExpectedOperationWrapperWithoutChangingEmptySuccessContract() {
        String unrelated = envelope("""
                <ArchiveInvoiceExtendedResponse xmlns="http://schemas.i2i.com/ei/wsdl/archive"></ArchiveInvoiceExtendedResponse>""");

        assertMalformed(() -> parser.parseCancelEArchiveInvoice(bytes(unrelated)),
                "CancelEArchiveInvoiceResponse");
    }

    private static String envelope(String wrapper) {
        return """
                <soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/">
                  <soapenv:Body>%s</soapenv:Body>
                </soapenv:Envelope>""".formatted(wrapper);
    }
    private static byte[] bytes(String xml) { return xml.getBytes(StandardCharsets.UTF_8); }

    private static void assertMalformed(ThrowingCallable operation, String messagePart) {
        assertThatThrownBy(operation)
                .isInstanceOfSatisfying(IzibizIntegrationException.class, exception -> {
                    assertThat(exception.category()).isEqualTo(IzibizFailureCategory.MALFORMED_RESPONSE);
                    assertThat(exception.getMessage()).contains(messagePart).doesNotContain("<soapenv:");
                });
    }
}
