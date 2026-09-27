package com.halerp.backend.einvoice.integration.soap;

import com.halerp.backend.einvoice.application.port.EInvoiceProviderPort;
import com.halerp.backend.einvoice.integration.security.EInvoiceCredentials;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class IzibizEInvoiceAdapterTests {
    private final IzibizSoapClient client = mock(IzibizSoapClient.class);
    private final IzibizSessionCache sessionCache = new IzibizSessionCache(new IzibizTransportProperties());
    private final IzibizEInvoiceAdapter adapter = new IzibizEInvoiceAdapter(client, sessionCache);
    private final EInvoiceCredentials credentials = new EInvoiceCredentials("user", "pass");

    @Test void reusesTheCachedSessionAcrossSeveralCallsInsteadOfLoggingInEveryTime() {
        when(client.login("user", "pass")).thenReturn(new IzibizLoginResult("session-1"));
        when(client.getInvoiceStatus("session-1", "IZI1", "uuid-1")).thenReturn(
                new IzibizInvoiceStatusResult("IZI1", "uuid-1", "OK", "d", "1300", "gd", "OUT"));

        adapter.getInvoiceStatus(credentials, "IZI1", "uuid-1");
        adapter.getInvoiceStatus(credentials, "IZI1", "uuid-1");
        adapter.getInvoiceStatus(credentials, "IZI1", "uuid-1");

        verify(client, times(1)).login("user", "pass");
        verify(client, times(3)).getInvoiceStatus("session-1", "IZI1", "uuid-1");
    }

    @Test void authenticationFailureInvalidatesTheSessionAndRetriesOnceWithAFreshLogin() {
        when(client.login("user", "pass"))
                .thenReturn(new IzibizLoginResult("stale-session"))
                .thenReturn(new IzibizLoginResult("fresh-session"));
        when(client.getInvoiceStatus("stale-session", "IZI1", "uuid-1"))
                .thenThrow(new IzibizIntegrationException(IzibizFailureCategory.AUTHENTICATION_FAILURE, "rejected"));
        when(client.getInvoiceStatus("fresh-session", "IZI1", "uuid-1")).thenReturn(
                new IzibizInvoiceStatusResult("IZI1", "uuid-1", "OK", "d", "1300", "gd", "OUT"));

        EInvoiceProviderPort.InvoiceStatus status = adapter.getInvoiceStatus(credentials, "IZI1", "uuid-1");

        assertThat(status.gibStatusCode()).isEqualTo("1300");
        verify(client, times(2)).login("user", "pass");
        verify(client).getInvoiceStatus("stale-session", "IZI1", "uuid-1");
        verify(client).getInvoiceStatus("fresh-session", "IZI1", "uuid-1");
    }

    @Test void authenticationFailureIsNotRetriedForeverAndTheSecondFailureIsPropagated() {
        when(client.login("user", "pass")).thenReturn(new IzibizLoginResult("session-1"));
        when(client.getInvoiceStatus("session-1", "IZI1", "uuid-1"))
                .thenThrow(new IzibizIntegrationException(IzibizFailureCategory.AUTHENTICATION_FAILURE, "rejected"));

        assertThatThrownBy(() -> adapter.getInvoiceStatus(credentials, "IZI1", "uuid-1"))
                .isInstanceOfSatisfying(IzibizIntegrationException.class, exception ->
                        assertThat(exception.category()).isEqualTo(IzibizFailureCategory.AUTHENTICATION_FAILURE));
        verify(client, times(2)).login("user", "pass");
    }

    @Test void nonAuthenticationFailuresAreNotRetried() {
        when(client.login("user", "pass")).thenReturn(new IzibizLoginResult("session-1"));
        when(client.getInvoiceStatus("session-1", "IZI1", "uuid-1"))
                .thenThrow(new IzibizIntegrationException(IzibizFailureCategory.HTTP_ERROR, "boom"));

        assertThatThrownBy(() -> adapter.getInvoiceStatus(credentials, "IZI1", "uuid-1"))
                .isInstanceOfSatisfying(IzibizIntegrationException.class, exception ->
                        assertThat(exception.category()).isEqualTo(IzibizFailureCategory.HTTP_ERROR));
        verify(client, times(1)).login("user", "pass");
        verify(client, times(1)).getInvoiceStatus(any(), any(), any());
    }

    @Test void explicitLoginPrimesTheCacheSoTheNextOperationSkipsLoggingInAgain() {
        when(client.login("user", "pass")).thenReturn(new IzibizLoginResult("session-1"));
        when(client.getInvoiceStatus("session-1", "IZI1", "uuid-1")).thenReturn(
                new IzibizInvoiceStatusResult("IZI1", "uuid-1", "OK", "d", "1300", "gd", "OUT"));

        adapter.login(credentials);
        adapter.getInvoiceStatus(credentials, "IZI1", "uuid-1");

        verify(client, times(1)).login("user", "pass");
    }
}
