package com.halerp.backend.hks.integration.soap;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.time.Duration;

@Component
@ConfigurationProperties(prefix = "halerp.hks.transport")
public class HksTransportProperties {
    private boolean enabled;
    private Duration connectTimeout = Duration.ofSeconds(10);
    private Duration readTimeout = Duration.ofSeconds(30);
    private int maxResponseBytes = 2_000_000;
    private int maxResultItems = 2_000;
    private int maxQueryWindowDays = 31;
    private int maxPersonIdentifiers = 100;
    private URI bildirimEndpoint = URI.create("https://ws.gtb.gov.tr:8443/HKSBildirimService");
    private URI genelEndpoint = URI.create("https://ws.gtb.gov.tr:8443/HKSGenelService");
    private URI urunEndpoint = URI.create("https://ws.gtb.gov.tr:8443/HKSUrunService");

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public Duration getConnectTimeout() { return connectTimeout; }
    public void setConnectTimeout(Duration connectTimeout) { this.connectTimeout = requirePositive(connectTimeout, "connect timeout"); }
    public Duration getReadTimeout() { return readTimeout; }
    public void setReadTimeout(Duration readTimeout) { this.readTimeout = requirePositive(readTimeout, "read timeout"); }
    public int getMaxResponseBytes() { return maxResponseBytes; }
    public void setMaxResponseBytes(int value) { if (value < 1024) throw new IllegalArgumentException("HKS response limit is too small"); maxResponseBytes = value; }
    public int getMaxResultItems() { return maxResultItems; }
    public void setMaxResultItems(int value) { if (value < 1) throw new IllegalArgumentException("HKS result limit must be positive"); maxResultItems = value; }
    public int getMaxQueryWindowDays() { return maxQueryWindowDays; }
    public void setMaxQueryWindowDays(int value) { if (value < 1 || value > 366) throw new IllegalArgumentException("HKS query window must be between 1 and 366 days"); maxQueryWindowDays = value; }
    public int getMaxPersonIdentifiers() { return maxPersonIdentifiers; }
    public void setMaxPersonIdentifiers(int value) { if (value < 1 || value > 1000) throw new IllegalArgumentException("HKS person query limit is invalid"); maxPersonIdentifiers = value; }
    public URI getBildirimEndpoint() { return bildirimEndpoint; }
    public void setBildirimEndpoint(URI value) { bildirimEndpoint = requireHttps(value); }
    public URI getGenelEndpoint() { return genelEndpoint; }
    public void setGenelEndpoint(URI value) { genelEndpoint = requireHttps(value); }
    public URI getUrunEndpoint() { return urunEndpoint; }
    public void setUrunEndpoint(URI value) { urunEndpoint = requireHttps(value); }

    private static Duration requirePositive(Duration value, String label) {
        if (value == null || value.isZero() || value.isNegative()) throw new IllegalArgumentException("HKS " + label + " must be positive");
        return value;
    }
    private static URI requireHttps(URI value) {
        if (value == null || !"https".equalsIgnoreCase(value.getScheme())) {
            throw new IllegalArgumentException("Production HKS endpoints must use HTTPS");
        }
        return value;
    }
}
