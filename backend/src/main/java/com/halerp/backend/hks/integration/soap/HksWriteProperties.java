package com.halerp.backend.hks.integration.soap;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
@ConfigurationProperties(prefix = "halerp.hks.write")
public class HksWriteProperties {
    private boolean dispatchEnabled;
    private boolean schedulingEnabled;
    /**
     * Fail-closed, source-specific kill switch for {@code SALE_KUNYE_ALLOCATION} notifications
     * (Phase 5D). The official outbound HKS sales contract is unverified, so sale notifications
     * must stay local-only - never claimed, never dispatched, never retried - even when
     * {@link #dispatchEnabled} is already true for the established incoming-goods source types.
     * Defaults to {@code false}; must be explicitly enabled once the outbound contract is verified.
     */
    private boolean saleDispatchEnabled;
    private Duration pollInterval = Duration.ofSeconds(30);
    private int claimBatchSize = 10;
    private Duration leaseDuration = Duration.ofMinutes(2);
    private int maxSafeRetryAttempts = 4;
    private Duration baseRetryDelay = Duration.ofSeconds(30);
    private Duration maxRetryDelay = Duration.ofMinutes(15);
    private String workerId = "halerp-hks-writer";

    public boolean isDispatchEnabled() { return dispatchEnabled; }
    public void setDispatchEnabled(boolean value) { dispatchEnabled = value; }
    public boolean isSchedulingEnabled() { return schedulingEnabled; }
    public void setSchedulingEnabled(boolean value) { schedulingEnabled = value; }
    public boolean isSaleDispatchEnabled() { return saleDispatchEnabled; }
    public void setSaleDispatchEnabled(boolean value) { saleDispatchEnabled = value; }
    public Duration getPollInterval() { return pollInterval; }
    public void setPollInterval(Duration value) { pollInterval = positive(value, "poll interval"); }
    public int getClaimBatchSize() { return claimBatchSize; }
    public void setClaimBatchSize(int value) { if (value < 1 || value > 100) throw new IllegalArgumentException("HKS claim batch size is invalid"); claimBatchSize = value; }
    public Duration getLeaseDuration() { return leaseDuration; }
    public void setLeaseDuration(Duration value) { leaseDuration = positive(value, "lease duration"); }
    public int getMaxSafeRetryAttempts() { return maxSafeRetryAttempts; }
    public void setMaxSafeRetryAttempts(int value) { if (value < 1 || value > 20) throw new IllegalArgumentException("HKS retry limit is invalid"); maxSafeRetryAttempts = value; }
    public Duration getBaseRetryDelay() { return baseRetryDelay; }
    public void setBaseRetryDelay(Duration value) { baseRetryDelay = positive(value, "base retry delay"); }
    public Duration getMaxRetryDelay() { return maxRetryDelay; }
    public void setMaxRetryDelay(Duration value) { maxRetryDelay = positive(value, "maximum retry delay"); }
    public String getWorkerId() { return workerId; }
    public void setWorkerId(String value) { if (value == null || value.isBlank() || value.length() > 160) throw new IllegalArgumentException("HKS worker ID is invalid"); workerId = value.trim(); }
    private static Duration positive(Duration value, String label) {
        if (value == null || value.isZero() || value.isNegative()) throw new IllegalArgumentException("HKS " + label + " must be positive");
        return value;
    }
}
