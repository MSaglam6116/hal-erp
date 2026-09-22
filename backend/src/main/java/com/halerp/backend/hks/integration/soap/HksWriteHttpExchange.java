package com.halerp.backend.hks.integration.soap;

import java.net.URI;
import java.time.Duration;

@FunctionalInterface
interface HksWriteHttpExchange {
    HksTransportResponse post(URI endpoint, String soapAction, byte[] requestBody, Duration timeout);
}
