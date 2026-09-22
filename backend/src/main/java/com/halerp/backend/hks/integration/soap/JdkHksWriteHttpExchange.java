package com.halerp.backend.hks.integration.soap;

import com.halerp.backend.hks.domain.HksDeliveryCertainty;
import com.halerp.backend.hks.domain.HksSubmissionOutcome;

import javax.net.ssl.SSLException;
import javax.net.ssl.SSLHandshakeException;
import java.io.IOException;
import java.net.ConnectException;
import java.net.URI;
import java.net.UnknownHostException;
import java.net.http.*;
import java.time.Duration;
import java.util.List;

final class JdkHksWriteHttpExchange implements HksWriteHttpExchange {
    private final HttpClient client;
    private final int maxResponseBytes;

    JdkHksWriteHttpExchange(Duration connectTimeout, int maxResponseBytes) {
        client = HttpClient.newBuilder().connectTimeout(connectTimeout)
                .followRedirects(HttpClient.Redirect.NEVER).build();
        this.maxResponseBytes = maxResponseBytes;
    }

    @Override public HksTransportResponse post(URI endpoint, String soapAction, byte[] requestBody, Duration timeout) {
        long started = System.nanoTime();
        HttpRequest request = HttpRequest.newBuilder(endpoint).timeout(timeout)
                .header("Content-Type", "text/xml; charset=utf-8")
                .header("SOAPAction", '"' + soapAction + '"')
                .POST(HttpRequest.BodyPublishers.ofByteArray(requestBody)).build();
        try {
            HttpResponse<java.io.InputStream> response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
            try (java.io.InputStream input = response.body()) {
                byte[] body = input.readNBytes(maxResponseBytes + 1);
                if (body.length > maxResponseBytes) {
                    throw failure(HksDeliveryCertainty.MAY_HAVE_BEEN_SENT, HksSubmissionOutcome.DATA_QUALITY_ERROR,
                            "HKS write response exceeded the configured safety limit", null, null);
                }
                return new HksTransportResponse(response.statusCode(), body,
                        Duration.ofNanos(System.nanoTime() - started));
            }
        } catch (HttpConnectTimeoutException | UnknownHostException | ConnectException exception) {
            throw failure(HksDeliveryCertainty.NOT_SENT, HksSubmissionOutcome.CONNECTION_FAILURE,
                    "HKS write connection could not be established", null, exception);
        } catch (SSLHandshakeException exception) {
            throw failure(HksDeliveryCertainty.NOT_SENT, HksSubmissionOutcome.TLS_ERROR,
                    "HKS write TLS handshake failed", null, exception);
        } catch (SSLException exception) {
            throw failure(HksDeliveryCertainty.MAY_HAVE_BEEN_SENT, HksSubmissionOutcome.TLS_ERROR,
                    "HKS write TLS exchange ended without a conclusive response", null, exception);
        } catch (HttpTimeoutException exception) {
            throw failure(HksDeliveryCertainty.MAY_HAVE_BEEN_SENT, HksSubmissionOutcome.TIMEOUT,
                    "HKS write response timed out", null, exception);
        } catch (IOException exception) {
            throw failure(HksDeliveryCertainty.MAY_HAVE_BEEN_SENT, HksSubmissionOutcome.CONNECTION_FAILURE,
                    "HKS write connection ended without a conclusive response", null, exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw failure(HksDeliveryCertainty.MAY_HAVE_BEEN_SENT, HksSubmissionOutcome.CONNECTION_FAILURE,
                    "HKS write was interrupted after dispatch", null, exception);
        }
    }

    private static HksWriteException failure(HksDeliveryCertainty certainty, HksSubmissionOutcome outcome,
                                             String message, Integer status, Throwable cause) {
        return new HksWriteException(certainty, outcome, message, status, List.of(), cause);
    }
}
