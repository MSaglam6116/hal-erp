package com.halerp.backend.hks.integration.security;

public interface HksKeyProvider {
    HksKeyMaterial activeKey();
    HksKeyMaterial keyForVersion(int version);
}
