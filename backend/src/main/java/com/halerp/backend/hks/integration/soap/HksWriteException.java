package com.halerp.backend.hks.integration.soap;

import com.halerp.backend.hks.domain.HksDeliveryCertainty;
import com.halerp.backend.hks.domain.HksSubmissionOutcome;

import java.util.List;

/** Contains sanitized classification only; request/response payloads are deliberately absent. */
public final class HksWriteException extends RuntimeException {
    private final HksDeliveryCertainty deliveryCertainty;
    private final HksSubmissionOutcome outcome;
    private final Integer httpStatus;
    private final List<String> remoteCodes;

    public HksWriteException(HksDeliveryCertainty certainty, HksSubmissionOutcome outcome, String safeMessage) {
        this(certainty, outcome, safeMessage, null, List.of(), null);
    }
    public HksWriteException(HksDeliveryCertainty certainty, HksSubmissionOutcome outcome, String safeMessage,
                             Integer httpStatus, List<String> remoteCodes, Throwable cause) {
        super(safeMessage, cause);
        this.deliveryCertainty = certainty;
        this.outcome = outcome;
        this.httpStatus = httpStatus;
        this.remoteCodes = remoteCodes == null ? List.of() : List.copyOf(remoteCodes);
    }
    public HksDeliveryCertainty deliveryCertainty() { return deliveryCertainty; }
    public HksSubmissionOutcome outcome() { return outcome; }
    public Integer httpStatus() { return httpStatus; }
    public List<String> remoteCodes() { return remoteCodes; }
}
