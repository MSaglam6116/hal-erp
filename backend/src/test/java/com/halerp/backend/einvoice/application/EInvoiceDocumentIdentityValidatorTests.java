package com.halerp.backend.einvoice.application;

import com.halerp.backend.einvoice.domain.EInvoiceDocumentType;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.assertj.core.api.Assertions.*;

class EInvoiceDocumentIdentityValidatorTests {
    private static final String NUMBER = "EFT2026000000001";
    private static final String UUID = "b3f1c2f0-1111-2222-3333-444455556666";
    private static final String SENDER = "4840847211";
    private static final String RECEIVER = "2222222222";
    private static final String ALIAS = "urn:mail:receiver@izibiz.com.tr";
    private final EInvoiceDocumentIdentityValidator validator = new EInvoiceDocumentIdentityValidator();

    @Test void extractsAndBindsMatchingEfaturaIdentity() {
        var identity = validator.validate(efatura(SENDER, RECEIVER, ALIAS), expected(EInvoiceDocumentType.EFATURA));

        assertThat(identity.invoiceNumber()).isEqualTo(NUMBER);
        assertThat(identity.invoiceUuid()).isEqualTo(UUID);
    }

    @Test void supportsASingleBoundedUblDocumentInsideZip() throws Exception {
        var identity = validator.validate(zip(efatura(SENDER, RECEIVER, ALIAS)),
                expected(EInvoiceDocumentType.EFATURA));

        assertThat(identity.invoiceNumber()).isEqualTo(NUMBER);
    }

    @Test void rejectsReceiverIdentityMismatchWithoutEchoingTheDocument() {
        byte[] content = efatura(SENDER, "9999999999", ALIAS);

        assertThatThrownBy(() -> validator.validate(content, expected(EInvoiceDocumentType.EFATURA)))
                .isInstanceOf(EInvoiceInvalidRequestException.class)
                .hasMessageContaining("receiver legal identity")
                .hasMessageNotContaining("9999999999")
                .hasMessageNotContaining("<Invoice");
    }

    @Test void rejectsSenderIdentityMismatch() {
        assertThatThrownBy(() -> validator.validate(
                efatura("1111111111", RECEIVER, ALIAS), expected(EInvoiceDocumentType.EFATURA)))
                .isInstanceOf(EInvoiceInvalidRequestException.class)
                .hasMessageContaining("supplier legal identity");
    }

    @Test void bindsAnElevenDigitReceiverAsTckn() {
        String tckn = "33333333333";
        byte[] document = EInvoiceTestDocumentFactory.invoice(NUMBER, UUID, "TEMELFATURA",
                SENDER, tckn, ALIAS);
        var expected = new EInvoiceDocumentIdentityValidator.ExpectedIdentity(EInvoiceDocumentType.EFATURA,
                SENDER, tckn, ALIAS, null, null);

        assertThat(validator.validate(document, expected).invoiceNumber()).isEqualTo(NUMBER);
    }

    @Test void rejectsRequestedIdentityThatDiffersFromTheUbl() {
        var expected = new EInvoiceDocumentIdentityValidator.ExpectedIdentity(EInvoiceDocumentType.EFATURA,
                SENDER, RECEIVER, ALIAS, "EFT2026000000002", UUID);

        assertThatThrownBy(() -> validator.validate(efatura(SENDER, RECEIVER, ALIAS), expected))
                .isInstanceOf(EInvoiceInvalidRequestException.class)
                .hasMessageContaining("requested invoice number");
    }

    @Test void enforcesEarchiveProfileAgainstTheAuthoritativeRoute() {
        byte[] archive = EInvoiceTestDocumentFactory.invoice("EAR2026000000001", UUID, "EARSIVFATURA",
                SENDER, RECEIVER, null);
        var expected = new EInvoiceDocumentIdentityValidator.ExpectedIdentity(EInvoiceDocumentType.EARSIV,
                SENDER, RECEIVER, null, null, null);

        assertThat(validator.validate(archive, expected).invoiceNumber()).isEqualTo("EAR2026000000001");
        assertThatThrownBy(() -> validator.validate(archive, expected(EInvoiceDocumentType.EFATURA)))
                .isInstanceOf(EInvoiceInvalidRequestException.class)
                .hasMessageContaining("profile");
    }

    @Test void receiverMailboxCannotOverrideTheAuthoritativeGibAlias() {
        assertThatThrownBy(() -> validator.validate(
                efatura(SENDER, RECEIVER, "urn:mail:other@izibiz.com.tr"),
                expected(EInvoiceDocumentType.EFATURA)))
                .isInstanceOf(EInvoiceInvalidRequestException.class)
                .hasMessageContaining("receiver mailbox");
    }

    @Test void rejectsDoctypeAndExternalEntityInputWithoutDisclosingPayload() {
        byte[] malicious = ("""
                <!DOCTYPE Invoice [<!ENTITY secret SYSTEM "file:///not-read">]>
                <Invoice xmlns="urn:oasis:names:specification:ubl:schema:xsd:Invoice-2">&secret;</Invoice>
                """).getBytes(StandardCharsets.UTF_8);

        assertThatThrownBy(() -> validator.validate(malicious, expected(EInvoiceDocumentType.EFATURA)))
                .isInstanceOf(EInvoiceInvalidRequestException.class)
                .hasMessage("Invoice content is not readable XML")
                .hasMessageNotContaining("file://");
    }

    private static byte[] efatura(String sender, String receiver, String alias) {
        return EInvoiceTestDocumentFactory.invoice(NUMBER, UUID, "TEMELFATURA", sender, receiver, alias);
    }

    private static EInvoiceDocumentIdentityValidator.ExpectedIdentity expected(EInvoiceDocumentType type) {
        return new EInvoiceDocumentIdentityValidator.ExpectedIdentity(type, SENDER, RECEIVER, ALIAS, null, null);
    }

    private static byte[] zip(byte[] content) throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            zip.putNextEntry(new ZipEntry("invoice.xml"));
            zip.write(content);
            zip.closeEntry();
        }
        return bytes.toByteArray();
    }
}
