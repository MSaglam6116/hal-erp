package com.halerp.backend.hks.integration.soap;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.*;

class JdkHksHttpExchangeTests {
    @Test void sendsSoap11ContentTypeQuotedActionAndExactBodyToLocalStub() throws Exception {
        AtomicReference<String> action = new AtomicReference<>();
        AtomicReference<String> contentType = new AtomicReference<>();
        AtomicReference<String> received = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/soap", exchange -> {
            action.set(exchange.getRequestHeaders().getFirst("SOAPAction"));
            contentType.set(exchange.getRequestHeaders().getFirst("Content-Type"));
            received.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] response = "<ok/>".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, response.length);
            exchange.getResponseBody().write(response);
            exchange.close();
        });
        server.start();
        try {
            byte[] body = "<soap/>".getBytes(StandardCharsets.UTF_8);
            HksTransportResponse response = new JdkHksHttpExchange(Duration.ofSeconds(2), 1024)
                    .post(URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/soap"),
                            "urn:read-action", body, Duration.ofSeconds(2));
            assertThat(response.statusCode()).isEqualTo(200);
            assertThat(action.get()).isEqualTo("\"urn:read-action\"");
            assertThat(contentType.get()).isEqualTo("text/xml; charset=utf-8");
            assertThat(received.get()).isEqualTo("<soap/>");
        } finally { server.stop(0); }
    }

    @Test void rejectsResponseBeyondConfiguredBoundWithoutReturningIt() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/soap", exchange -> {
            byte[] response = "x".repeat(2048).getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, response.length);
            exchange.getResponseBody().write(response);
            exchange.close();
        });
        server.start();
        try {
            JdkHksHttpExchange client = new JdkHksHttpExchange(Duration.ofSeconds(2), 1024);
            assertThatThrownBy(() -> client.post(
                    URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/soap"),
                    "urn:read", new byte[0], Duration.ofSeconds(2)))
                    .isInstanceOfSatisfying(HksIntegrationException.class,
                            exception -> assertThat(exception.category()).isEqualTo(HksFailureCategory.DATA_QUALITY_ERROR));
        } finally { server.stop(0); }
    }

    @Test void normalizesTimeoutWithoutIncludingRequestBody() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/soap", exchange -> {
            try { Thread.sleep(500); } catch (InterruptedException ignored) { Thread.currentThread().interrupt(); }
            exchange.close();
        });
        server.start();
        try {
            JdkHksHttpExchange client = new JdkHksHttpExchange(Duration.ofSeconds(2), 1024);
            assertThatThrownBy(() -> client.post(
                    URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/soap"),
                    "urn:read", "secret-body".getBytes(StandardCharsets.UTF_8), Duration.ofMillis(50)))
                    .isInstanceOfSatisfying(HksIntegrationException.class, exception -> {
                        assertThat(exception.category()).isEqualTo(HksFailureCategory.TIMEOUT);
                        assertThat(exception.getMessage()).doesNotContain("secret-body");
                    });
        } finally { server.stop(0); }
    }

    @Test void normalizesConnectionReset() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/soap", exchange -> exchange.close());
        server.start();
        try {
            JdkHksHttpExchange client = new JdkHksHttpExchange(Duration.ofSeconds(2), 1024);
            assertThatThrownBy(() -> client.post(
                    URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/soap"),
                    "urn:read", new byte[0], Duration.ofSeconds(2)))
                    .isInstanceOfSatisfying(HksIntegrationException.class,
                            exception -> assertThat(exception.category()).isEqualTo(HksFailureCategory.HTTP_ERROR));
        } finally { server.stop(0); }
    }
}
