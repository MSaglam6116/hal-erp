package com.halerp.backend.einvoice.integration.soap;

import com.halerp.backend.einvoice.application.port.EInvoiceProviderAuthentication;
import com.halerp.backend.einvoice.application.port.EInvoiceProviderPort;
import com.halerp.backend.einvoice.integration.security.EInvoiceCredentials;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class IzibizEInvoiceAdapterTests {
    private final IzibizSoapClient client = mock(IzibizSoapClient.class);
    private final IzibizSessionCache sessionCache = new IzibizSessionCache(new IzibizTransportProperties());
    private final IzibizEInvoiceAdapter adapter = new IzibizEInvoiceAdapter(client, sessionCache);
    private final UUID organizationId = UUID.randomUUID();
    private final UUID accountId = UUID.randomUUID();
    private final EInvoiceProviderAuthentication authentication = authentication(
            organizationId, accountId, 1, "user", "pass");

    @Test void reusesTheCachedSessionAcrossSeveralCallsForTheSameAccount() {
        when(client.login("user", "pass")).thenReturn(new IzibizLoginResult("session-1"));
        successfulStatus("session-1");

        adapter.getInvoiceStatus(authentication, "IZI1", "uuid-1");
        adapter.getInvoiceStatus(authentication, "IZI1", "uuid-1");
        adapter.getInvoiceStatus(authentication, "IZI1", "uuid-1");

        verify(client, times(1)).login("user", "pass");
        verify(client, times(3)).getInvoiceStatus("session-1", "IZI1", "uuid-1");
    }

    @Test void sameUsernameOnDifferentAccountsDoesNotReuseTheOtherAccountsSession() {
        EInvoiceProviderAuthentication other = authentication(
                organizationId, UUID.randomUUID(), 1, "user", "other-pass");
        when(client.login("user", "pass")).thenReturn(new IzibizLoginResult("first-session"));
        when(client.login("user", "other-pass")).thenReturn(new IzibizLoginResult("second-session"));
        successfulStatus("first-session");
        successfulStatus("second-session");

        adapter.getInvoiceStatus(authentication, "IZI1", "uuid-1");
        adapter.getInvoiceStatus(other, "IZI1", "uuid-1");

        verify(client).getInvoiceStatus("first-session", "IZI1", "uuid-1");
        verify(client).getInvoiceStatus("second-session", "IZI1", "uuid-1");
    }

    @Test void sameUsernameOnDifferentOrganizationsDoesNotReuseTheOtherOrganizationsSession() {
        EInvoiceProviderAuthentication other = authentication(
                UUID.randomUUID(), UUID.randomUUID(), 1, "user", "organization-b-pass");
        when(client.login("user", "pass")).thenReturn(new IzibizLoginResult("organization-a-session"));
        when(client.login("user", "organization-b-pass"))
                .thenReturn(new IzibizLoginResult("organization-b-session"));
        successfulStatus("organization-a-session");
        successfulStatus("organization-b-session");

        adapter.getInvoiceStatus(authentication, "IZI1", "uuid-1");
        adapter.getInvoiceStatus(other, "IZI1", "uuid-1");

        verify(client).getInvoiceStatus("organization-a-session", "IZI1", "uuid-1");
        verify(client).getInvoiceStatus("organization-b-session", "IZI1", "uuid-1");
    }

    @Test void credentialRotationCannotReuseThePreviousGenerationSession() {
        EInvoiceProviderAuthentication rotated = authentication(
                organizationId, accountId, 2, "user", "rotated-pass");
        when(client.login("user", "pass")).thenReturn(new IzibizLoginResult("old-session"));
        when(client.login("user", "rotated-pass")).thenReturn(new IzibizLoginResult("rotated-session"));
        successfulStatus("old-session");
        successfulStatus("rotated-session");

        adapter.getInvoiceStatus(authentication, "IZI1", "uuid-1");
        adapter.getInvoiceStatus(rotated, "IZI1", "uuid-1");

        verify(client).getInvoiceStatus("old-session", "IZI1", "uuid-1");
        verify(client).getInvoiceStatus("rotated-session", "IZI1", "uuid-1");
    }

    @Test void authenticationFailureInvalidatesOnlyTheRejectedAccountAndRetriesWithAFreshLogin() {
        EInvoiceProviderAuthentication other = authentication(
                organizationId, UUID.randomUUID(), 1, "user", "other-pass");
        when(client.login("user", "pass"))
                .thenReturn(new IzibizLoginResult("stale-session"))
                .thenReturn(new IzibizLoginResult("fresh-session"));
        when(client.login("user", "other-pass")).thenReturn(new IzibizLoginResult("other-session"));
        when(client.getInvoiceStatus("stale-session", "IZI1", "uuid-1"))
                .thenThrow(new IzibizIntegrationException(IzibizFailureCategory.AUTHENTICATION_FAILURE, "rejected"));
        successfulStatus("fresh-session");
        successfulStatus("other-session");

        adapter.getInvoiceStatus(other, "IZI1", "uuid-1");
        EInvoiceProviderPort.InvoiceStatus status = adapter.getInvoiceStatus(authentication, "IZI1", "uuid-1");
        adapter.getInvoiceStatus(other, "IZI1", "uuid-1");

        assertThat(status.gibStatusCode()).isEqualTo("1300");
        verify(client, times(2)).login("user", "pass");
        verify(client, times(1)).login("user", "other-pass");
        verify(client, times(2)).getInvoiceStatus("other-session", "IZI1", "uuid-1");
    }

    @Test void authenticationFailureIsNotRetriedForeverAndTheSecondFailureIsPropagated() {
        when(client.login("user", "pass")).thenReturn(new IzibizLoginResult("session-1"));
        when(client.getInvoiceStatus("session-1", "IZI1", "uuid-1"))
                .thenThrow(new IzibizIntegrationException(IzibizFailureCategory.AUTHENTICATION_FAILURE, "rejected"));

        assertThatThrownBy(() -> adapter.getInvoiceStatus(authentication, "IZI1", "uuid-1"))
                .isInstanceOfSatisfying(IzibizIntegrationException.class, exception ->
                        assertThat(exception.category()).isEqualTo(IzibizFailureCategory.AUTHENTICATION_FAILURE));
        verify(client, times(2)).login("user", "pass");
    }

    @Test void nonAuthenticationFailuresAreNotRetried() {
        when(client.login("user", "pass")).thenReturn(new IzibizLoginResult("session-1"));
        when(client.getInvoiceStatus("session-1", "IZI1", "uuid-1"))
                .thenThrow(new IzibizIntegrationException(IzibizFailureCategory.HTTP_ERROR, "boom"));

        assertThatThrownBy(() -> adapter.getInvoiceStatus(authentication, "IZI1", "uuid-1"))
                .isInstanceOfSatisfying(IzibizIntegrationException.class, exception ->
                        assertThat(exception.category()).isEqualTo(IzibizFailureCategory.HTTP_ERROR));
        verify(client, times(1)).login("user", "pass");
        verify(client, times(1)).getInvoiceStatus(any(), any(), any());
    }

    @Test void explicitLoginPrimesOnlyThatAccountContext() {
        when(client.login("user", "pass")).thenReturn(new IzibizLoginResult("session-1"));
        successfulStatus("session-1");

        adapter.login(authentication);
        adapter.getInvoiceStatus(authentication, "IZI1", "uuid-1");

        verify(client, times(1)).login("user", "pass");
    }

    @Test void matchingSendInvoiceResponseIdentityIsAccepted() {
        when(client.login("user", "pass")).thenReturn(new IzibizLoginResult("session-1"));
        when(client.sendInvoice(eq("session-1"), any(), any(), any(), any(), eq("EFT2026000000001"),
                any(), any())).thenReturn(new IzibizSendInvoiceResult("EFT2026000000001"));
        EInvoiceProviderPort.SendInvoiceCommand command = new EInvoiceProviderPort.SendInvoiceCommand(
                "4840847211", "urn:mail:sender", "2222222222", "urn:mail:receiver",
                "EFT2026000000001", "b3f1c2f0-1111-2222-3333-444455556666", new byte[]{1});

        assertThatCode(() -> adapter.sendInvoice(authentication, command)).doesNotThrowAnyException();
    }

    @Test void sendInvoiceResponseForAnotherDocumentIsRejectedAsMismatchedIdentity() {
        when(client.login("user", "pass")).thenReturn(new IzibizLoginResult("session-1"));
        when(client.sendInvoice(eq("session-1"), any(), any(), any(), any(), eq("EFT2026000000001"),
                any(), any())).thenReturn(new IzibizSendInvoiceResult("EFT2026000000999"));
        EInvoiceProviderPort.SendInvoiceCommand command = new EInvoiceProviderPort.SendInvoiceCommand(
                "4840847211", "urn:mail:sender", "2222222222", "urn:mail:receiver",
                "EFT2026000000001", "b3f1c2f0-1111-2222-3333-444455556666", new byte[]{1});

        assertThatThrownBy(() -> adapter.sendInvoice(authentication, command))
                .isInstanceOfSatisfying(IzibizIntegrationException.class, exception -> {
                    assertThat(exception.category()).isEqualTo(IzibizFailureCategory.MALFORMED_RESPONSE);
                    assertThat(exception.getMessage()).doesNotContain("EFT2026000000999");
                });
        verify(client, times(1)).sendInvoice(any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test void validRegisteredAndUnregisteredTaxpayerEvidenceIsNormalized() {
        when(client.login("user", "pass")).thenReturn(new IzibizLoginResult("session-1"));
        when(client.checkUser("session-1", "1234567890")).thenReturn(
                new IzibizCheckUserResult(true, "1234567890", "urn:mail:receiver", "Receiver A.S."));
        when(client.checkUser("session-1", "2222222222")).thenReturn(
                new IzibizCheckUserResult(false, null, null, null));

        assertThat(adapter.checkUser(authentication, "1234567890"))
                .isEqualTo(new EInvoiceProviderPort.TaxpayerLookup(true, "urn:mail:receiver", "Receiver A.S."));
        assertThat(adapter.checkUser(authentication, "2222222222").registered()).isFalse();
    }

    @Test void taxpayerEvidenceForAnotherIdentifierFailsClosed() {
        when(client.login("user", "pass")).thenReturn(new IzibizLoginResult("session-1"));
        when(client.checkUser("session-1", "1234567890")).thenReturn(
                new IzibizCheckUserResult(true, "9999999999", "urn:mail:other", "Other"));

        assertMalformed(() -> adapter.checkUser(authentication, "1234567890"), "taxpayer response");
    }

    @Test void archiveSendRequiresNormalizedAcceptanceEvidence() {
        when(client.login("user", "pass")).thenReturn(new IzibizLoginResult("session-1"));
        when(client.sendArchiveInvoice("session-1", new byte[]{1})).thenReturn(
                new IzibizArchiveSendResult("EAR2026000000001", "web-key"));

        assertThat(adapter.sendArchiveInvoice(authentication, new byte[]{1}))
                .isEqualTo(new EInvoiceProviderPort.ArchiveSendResult("EAR2026000000001", "web-key"));
    }

    @Test void successLookingArchiveResultWithoutWebKeyFailsClosed() {
        when(client.login("user", "pass")).thenReturn(new IzibizLoginResult("session-1"));
        when(client.sendArchiveInvoice(eq("session-1"), any())).thenReturn(
                new IzibizArchiveSendResult("EAR2026000000001", null));

        assertMalformed(() -> adapter.sendArchiveInvoice(authentication, new byte[]{1}), "acceptance evidence");
    }

    @Test void statusAndQueryResultsMustCorrelateToTheRequestedDocument() {
        String invoiceId = "EFT2026000000001";
        String invoiceUuid = "b3f1c2f0-1111-2222-3333-444455556666";
        when(client.login("user", "pass")).thenReturn(new IzibizLoginResult("session-1"));
        when(client.getInvoiceStatus("session-1", invoiceId, invoiceUuid)).thenReturn(
                new IzibizInvoiceStatusResult("EFT2026000000999", invoiceUuid,
                        "BASARILI", null, "1300", null, "OUT"));
        when(client.getInvoice("session-1", invoiceId, invoiceUuid)).thenReturn(
                new IzibizInvoiceResult(List.of(new IzibizInvoiceResult.Entry(invoiceId,
                        "aaaaaaaa-1111-2222-3333-444455556666", "BASARILI", null,
                        "1300", null, "content"))));

        assertMalformed(() -> adapter.getInvoiceStatus(authentication, invoiceId, invoiceUuid), "status response");
        assertMalformed(() -> adapter.getInvoice(authentication, invoiceId, invoiceUuid), "GetInvoice response");
    }

    @Test void archiveStatusMustCorrelateToTheRequestedDocument() {
        String invoiceId = "EAR2026000000001";
        String invoiceUuid = "b3f1c2f0-1111-2222-3333-444455556666";
        when(client.login("user", "pass")).thenReturn(new IzibizLoginResult("session-1"));
        when(client.getEArchiveInvoiceStatus("session-1", invoiceUuid)).thenReturn(
                new IzibizArchiveStatusResult("EAR2026000000999", invoiceUuid,
                        "BASARILI", null, null, null, "web-key"));

        assertMalformed(() -> adapter.getArchiveInvoiceStatus(authentication, invoiceId, invoiceUuid),
                "archive status response");
    }

    private void successfulStatus(String sessionId) {
        when(client.getInvoiceStatus(sessionId, "IZI1", "uuid-1")).thenReturn(
                new IzibizInvoiceStatusResult("IZI1", "uuid-1", "OK", "d", "1300", "gd", "OUT"));
    }

    private static void assertMalformed(org.assertj.core.api.ThrowableAssert.ThrowingCallable operation,
                                        String messagePart) {
        assertThatThrownBy(operation)
                .isInstanceOfSatisfying(IzibizIntegrationException.class, exception -> {
                    assertThat(exception.category()).isEqualTo(IzibizFailureCategory.MALFORMED_RESPONSE);
                    assertThat(exception.getMessage()).contains(messagePart);
                });
    }

    private static EInvoiceProviderAuthentication authentication(UUID organizationId, UUID accountId,
                                                                  long credentialVersion, String username,
                                                                  String password) {
        return new EInvoiceProviderAuthentication(organizationId, accountId, credentialVersion,
                new EInvoiceCredentials(username, password));
    }
}
