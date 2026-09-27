package com.halerp.backend.einvoice.integration.soap;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.time.Duration;

@Component
@ConfigurationProperties(prefix = "halerp.einvoice.transport")
public class IzibizTransportProperties {
    private boolean enabled;
    private Duration connectTimeout = Duration.ofSeconds(10);
    private Duration readTimeout = Duration.ofSeconds(30);
    private int maxResponseBytes = 5_000_000;
    private String applicationName = "HAL_ERP";
    // Izibiz keeps a Login session active for 8 hours; cache below that with a safety margin so we
    // never present a session the server has already dropped.
    private Duration sessionTtl = Duration.ofHours(7).plusMinutes(30);
    // Izibiz's public test environment. Production deployment must supply its own endpoints.
    private URI authenticationEndpoint = URI.create("https://efaturatest.izibiz.com.tr/AuthenticationWS");
    private URI einvoiceEndpoint = URI.create("https://efaturatest.izibiz.com.tr/EInvoiceWS");
    private URI earchiveEndpoint = URI.create("https://efaturatest.izibiz.com.tr/EIArchiveWS/EFaturaArchive");

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public Duration getConnectTimeout() { return connectTimeout; }
    public void setConnectTimeout(Duration connectTimeout) { this.connectTimeout = requirePositive(connectTimeout, "connect timeout"); }
    public Duration getReadTimeout() { return readTimeout; }
    public void setReadTimeout(Duration readTimeout) { this.readTimeout = requirePositive(readTimeout, "read timeout"); }
    public int getMaxResponseBytes() { return maxResponseBytes; }
    public void setMaxResponseBytes(int value) { if (value < 1024) throw new IllegalArgumentException("Izibiz response limit is too small"); maxResponseBytes = value; }
    public String getApplicationName() { return applicationName; }
    public void setApplicationName(String value) { if (value == null || value.isBlank()) throw new IllegalArgumentException("Izibiz application name is required"); applicationName = value.trim(); }
    public Duration getSessionTtl() { return sessionTtl; }
    public void setSessionTtl(Duration sessionTtl) { this.sessionTtl = requirePositive(sessionTtl, "session TTL"); }
    public URI getAuthenticationEndpoint() { return authenticationEndpoint; }
    public void setAuthenticationEndpoint(URI value) { authenticationEndpoint = requireHttps(value); }
    public URI getEinvoiceEndpoint() { return einvoiceEndpoint; }
    public void setEinvoiceEndpoint(URI value) { einvoiceEndpoint = requireHttps(value); }
    public URI getEarchiveEndpoint() { return earchiveEndpoint; }
    public void setEarchiveEndpoint(URI value) { earchiveEndpoint = requireHttps(value); }

    private static Duration requirePositive(Duration value, String label) {
        if (value == null || value.isZero() || value.isNegative()) throw new IllegalArgumentException("Izibiz " + label + " must be positive");
        return value;
    }
    private static URI requireHttps(URI value) {
        if (value == null || !"https".equalsIgnoreCase(value.getScheme())) {
            throw new IllegalArgumentException("Izibiz endpoints must use HTTPS");
        }
        return value;
    }
}
