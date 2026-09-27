package com.halerp.backend.einvoice.integration.soap;

import java.io.IOException;
import java.io.InputStream;
import java.net.ConnectException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;

final class JdkIzibizHttpExchange implements IzibizHttpExchange {
    private final HttpClient client;
    private final int maxResponseBytes;

    JdkIzibizHttpExchange(Duration connectTimeout, int maxResponseBytes) {
        this.client = HttpClient.newBuilder()
                .connectTimeout(connectTimeout)
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
        this.maxResponseBytes = maxResponseBytes;
    }

    @Override
    public IzibizTransportResponse post(URI endpoint, byte[] requestBody, Duration timeout) {
        long started = System.nanoTime();
        HttpRequest request = HttpRequest.newBuilder(endpoint)
                .timeout(timeout)
                .header("Content-Type", "text/xml; charset=utf-8")
                .header("SOAPAction", "\"\"")
                .POST(HttpRequest.BodyPublishers.ofByteArray(requestBody))
                .build();
        try {
            HttpResponse<InputStream> response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
            try (InputStream input = response.body()) {
                byte[] body = input.readNBytes(maxResponseBytes + 1);
                if (body.length > maxResponseBytes) {
                    throw new IzibizIntegrationException(IzibizFailureCategory.MALFORMED_RESPONSE,
                            "Izibiz response exceeded the configured safety limit");
                }
                return new IzibizTransportResponse(response.statusCode(), body,
                        Duration.ofNanos(System.nanoTime() - started));
            }
        } catch (HttpTimeoutException exception) {
            throw new IzibizIntegrationException(IzibizFailureCategory.TIMEOUT, "Izibiz request timed out", exception);
        } catch (javax.net.ssl.SSLException exception) {
            throw new IzibizIntegrationException(IzibizFailureCategory.TLS_ERROR, "Izibiz TLS connection failed", exception);
        } catch (ConnectException exception) {
            throw new IzibizIntegrationException(IzibizFailureCategory.HTTP_ERROR, "Izibiz connection failed", exception);
        } catch (IOException exception) {
            throw new IzibizIntegrationException(IzibizFailureCategory.HTTP_ERROR, "Izibiz transport failed", exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IzibizIntegrationException(IzibizFailureCategory.HTTP_ERROR, "Izibiz request was interrupted", exception);
        }
    }
}
