package com.halerp.backend.einvoice.integration.mock;

import com.halerp.backend.einvoice.application.port.EInvoiceProviderAuthentication;
import com.halerp.backend.einvoice.application.port.EInvoiceProviderException;
import com.halerp.backend.einvoice.integration.security.EInvoiceCredentials;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MockEInvoiceAdapterTests {
    private static final String NUMBER = "EAR2026000000001";
    private static final String DOCUMENT_UUID = "b3f1c2f0-1111-2222-3333-444455556666";
    private final MockEInvoiceAdapter adapter = new MockEInvoiceAdapter();
    private final EInvoiceProviderAuthentication authentication = new EInvoiceProviderAuthentication(
            UUID.randomUUID(), UUID.randomUUID(), 1, new EInvoiceCredentials("synthetic", "synthetic"));

    @Test void archiveAcceptanceAndStatusRemainBoundToTheSubmittedIdentity() {
        var result = adapter.sendArchiveInvoice(authentication, content());
        assertThat(result.invoiceId()).isEqualTo(NUMBER);
        assertThat(result.webKey()).isEqualTo("MOCK-" + DOCUMENT_UUID);
        var status = adapter.getArchiveInvoiceStatus(authentication, NUMBER, DOCUMENT_UUID);
        assertThat(status.invoiceId()).isEqualTo(NUMBER);
        assertThat(status.uuid()).isEqualTo(DOCUMENT_UUID);
        assertThat(status.webKey()).isEqualTo(result.webKey());
    }

    @Test void singleDocumentZipRetainsTheSameIdentity() throws Exception {
        var archive = new ByteArrayOutputStream();
        try (var zip = new ZipOutputStream(archive)) {
            zip.putNextEntry(new ZipEntry("invoice.xml"));
            zip.write(content()); zip.closeEntry();
        }
        assertThat(adapter.sendArchiveInvoice(authentication, archive.toByteArray()).invoiceId()).isEqualTo(NUMBER);
    }

    @Test void ambiguousZipIsNotAccepted() throws Exception {
        var archive = new ByteArrayOutputStream();
        try (var zip = new ZipOutputStream(archive)) {
            for (String name : new String[]{"one.xml", "two.xml"}) {
                zip.putNextEntry(new ZipEntry(name)); zip.write(content()); zip.closeEntry();
            }
        }
        assertMalformed(archive.toByteArray());
    }

    @Test void duplicateIdentityIsNotAccepted() {
        assertMalformed(new String(content(), StandardCharsets.UTF_8)
                .replace("</Invoice>", "<cbc:ID>EAR2026000000002</cbc:ID></Invoice>").getBytes(StandardCharsets.UTF_8));
    }

    @Test void externalEntitiesAreRejectedWithoutReturningContent() {
        assertMalformed(("<!DOCTYPE Invoice [<!ENTITY x SYSTEM 'file:///must-never-be-read'>]>"
                + new String(content(), StandardCharsets.UTF_8)).getBytes(StandardCharsets.UTF_8));
    }

    @Test void mockRoutingIsOnlyASyntheticConventionAndUsesTheCurrentAuthenticationContract() {
        adapter.login(authentication);
        assertThat(adapter.checkUser(authentication, "1234567890").registered()).isTrue();
        assertThat(adapter.checkUser(authentication, "33333333333").registered()).isFalse();
        var status = adapter.getInvoiceStatus(authentication, NUMBER, DOCUMENT_UUID);
        assertThat(status.id()).isEqualTo(NUMBER);
        assertThat(status.uuid()).isEqualTo(DOCUMENT_UUID);
        adapter.cancelArchiveInvoice(authentication, DOCUMENT_UUID, NUMBER, "Synthetic cancellation");
    }

    private void assertMalformed(byte[] content) {
        assertThatThrownBy(() -> adapter.sendArchiveInvoice(authentication, content))
                .isInstanceOfSatisfying(EInvoiceProviderException.class, error ->
                        assertThat(error.failureCategory()).isEqualTo(EInvoiceProviderException.FailureCategory.MALFORMED_RESPONSE))
                .hasMessageNotContaining("<Invoice").hasMessageNotContaining("file:///");
    }

    private byte[] content() {
        return ("<Invoice xmlns='urn:oasis:names:specification:ubl:schema:xsd:Invoice-2' "
                + "xmlns:cbc='urn:oasis:names:specification:ubl:schema:xsd:CommonBasicComponents-2'>"
                + "<cbc:ID>" + NUMBER + "</cbc:ID><cbc:UUID>" + DOCUMENT_UUID + "</cbc:UUID></Invoice>")
                .getBytes(StandardCharsets.UTF_8);
    }
}
