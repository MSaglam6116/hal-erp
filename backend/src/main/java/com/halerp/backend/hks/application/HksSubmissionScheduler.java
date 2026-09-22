package com.halerp.backend.hks.application;

import com.halerp.backend.hks.integration.soap.HksWriteProperties;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Disabled by default; no business logic or direct SOAP access lives in the scheduler. */
@Component
public class HksSubmissionScheduler {
    private final HksSubmissionWorker worker;
    private final HksWriteProperties properties;

    public HksSubmissionScheduler(HksSubmissionWorker worker, HksWriteProperties properties) {
        this.worker = worker; this.properties = properties;
    }

    @Scheduled(fixedDelayString = "${halerp.hks.write.poll-interval:PT30S}")
    public void poll() {
        if (properties.isSchedulingEnabled() && properties.isDispatchEnabled()) worker.pollOnce();
    }
}
