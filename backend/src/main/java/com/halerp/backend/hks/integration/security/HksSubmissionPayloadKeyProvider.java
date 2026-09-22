package com.halerp.backend.hks.integration.security;

/** Separate key namespace for encrypted HKS command payloads. */
public interface HksSubmissionPayloadKeyProvider {
    HksKeyMaterial activeKey();
    HksKeyMaterial keyForVersion(int version);
}
