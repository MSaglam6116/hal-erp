package com.halerp.backend.einvoice.application;

import com.halerp.backend.einvoice.api.dto.IssueSaleEInvoiceRequest;
import com.halerp.backend.einvoice.domain.EInvoiceDocumentType;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import static org.assertj.core.api.Assertions.*;

class EInvoiceDocumentSizeContractTests {
    private final EInvoiceDocumentIdentityValidator validator = new EInvoiceDocumentIdentityValidator();
    private static final String UUID = "b3f1c2f0-1111-2222-3333-444455556666";
    private final EInvoiceDocumentIdentityValidator.ExpectedIdentity expected =
            new EInvoiceDocumentIdentityValidator.ExpectedIdentity(EInvoiceDocumentType.EFATURA,
                    "1111111111", "2222222222", "urn:mail:synthetic-receiver", null, null);

    @Test void base64RequestLengthLimitRemainsAuthoritative() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var beanValidator = factory.getValidator();
            assertThat(beanValidator.validate(new IssueSaleEInvoiceRequest("A".repeat(6_000_000)))).isEmpty();
            assertThat(beanValidator.validate(new IssueSaleEInvoiceRequest("A".repeat(6_000_001))))
                    .anyMatch(violation -> violation.getPropertyPath().toString().equals("contentBase64"));
        }
    }
    @Test void validXmlAtRawRequestCapacityStillValidatesExactly() {
        String xml = new String(EInvoiceTestDocumentFactory.invoice("EFT2026000000001", UUID, "TEMELFATURA",
                "1111111111", "2222222222", "urn:mail:synthetic-receiver"), StandardCharsets.UTF_8);
        String note = "<cbc:Note>" + "x".repeat(4_500_000 - xml.getBytes(StandardCharsets.UTF_8).length
                - "<cbc:Note></cbc:Note>".length()) + "</cbc:Note>";
        byte[] content = xml.replace("</Invoice>", note + "</Invoice>").getBytes(StandardCharsets.UTF_8);
        assertThat(content.length).isEqualTo(4_500_000);
        assertThat(Base64.getEncoder().encodeToString(content)).hasSize(6_000_000);
        assertThat(validator.validate(content, expected).invoiceUuid()).isEqualTo(UUID);
    }
    @Test void invalidAndOversizedDocumentsAreStillRejectedLocally() {
        assertThatThrownBy(() -> validator.validate("not XML".getBytes(StandardCharsets.UTF_8), expected))
                .isInstanceOf(EInvoiceInvalidRequestException.class);
        assertThatThrownBy(() -> validator.validate(new byte[6_000_001], expected))
                .isInstanceOf(EInvoiceInvalidRequestException.class).hasMessageContaining("supported size");
    }
}
