package com.halerp.backend.hks.integration.soap;

import java.time.Duration;

record HksTransportResponse(int statusCode, byte[] body, Duration latency) {
    HksTransportResponse {
        body = body == null ? new byte[0] : body.clone();
    }
    @Override public byte[] body() { return body.clone(); }
}
