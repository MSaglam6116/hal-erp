package com.halerp.backend.hks.integration.soap;

import java.io.IOException;
import java.net.ConnectException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

final class JdkHksHttpExchange implements HksHttpExchange {
    private final HttpClient client;
    private final int maxResponseBytes;

    JdkHksHttpExchange(Duration connectTimeout, int maxResponseBytes) {
        this.client = HttpClient.newBuilder()
                .connectTimeout(connectTimeout)
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
        this.maxResponseBytes = maxResponseBytes;
    }

    @Override
    public HksTransportResponse post(URI endpoint, String soapAction, byte[] requestBody, Duration timeout) {
        long started = System.nanoTime();
        HttpRequest request = HttpRequest.newBuilder(endpoint)
                .timeout(timeout)
                .header("Content-Type", "text/xml; charset=utf-8")
                .header("SOAPAction", '"' + soapAction + '"')
                .POST(HttpRequest.BodyPublishers.ofByteArray(requestBody))
                .build();
        try {
            HttpResponse<java.io.InputStream> response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
            try (java.io.InputStream input = response.body()) {
                byte[] body = input.readNBytes(maxResponseBytes + 1);
                if (body.length > maxResponseBytes) {
                    throw new HksIntegrationException(HksFailureCategory.DATA_QUALITY_ERROR,
                            "HKS response exceeded the configured safety limit");
                }
                return new HksTransportResponse(response.statusCode(), body,
                        Duration.ofNanos(System.nanoTime() - started));
            }
        } catch (java.net.http.HttpTimeoutException exception) {
            throw new HksIntegrationException(HksFailureCategory.TIMEOUT, "HKS read timed out", exception);
        } catch (javax.net.ssl.SSLException exception) {
            throw new HksIntegrationException(HksFailureCategory.TLS_ERROR, "HKS TLS connection failed", exception);
        } catch (ConnectException exception) {
            throw new HksIntegrationException(HksFailureCategory.HTTP_ERROR, "HKS connection failed", exception);
        } catch (IOException exception) {
            throw new HksIntegrationException(HksFailureCategory.HTTP_ERROR, "HKS transport failed", exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new HksIntegrationException(HksFailureCategory.HTTP_ERROR, "HKS read was interrupted", exception);
        }
    }
}
