package com.halerp.backend.hks.integration.soap;

import java.util.List;

/** Carries only sanitized metadata. SOAP XML and credentials are deliberately excluded. */
public final class HksIntegrationException extends RuntimeException {
    private final HksFailureCategory category;
    private final List<String> remoteCodes;

    public HksIntegrationException(HksFailureCategory category, String safeMessage) {
        this(category, safeMessage, List.of(), null);
    }

    public HksIntegrationException(HksFailureCategory category, String safeMessage, Throwable cause) {
        this(category, safeMessage, List.of(), cause);
    }

    public HksIntegrationException(HksFailureCategory category, String safeMessage,
                                   List<String> remoteCodes, Throwable cause) {
        super(safeMessage, cause);
        this.category = category;
        this.remoteCodes = remoteCodes == null ? List.of() : List.copyOf(remoteCodes);
    }

    public HksFailureCategory category() { return category; }
    public List<String> remoteCodes() { return remoteCodes; }
}
