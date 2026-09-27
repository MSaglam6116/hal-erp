package com.halerp.backend.einvoice.integration.soap;

import java.time.Duration;

record IzibizTransportResponse(int statusCode, byte[] body, Duration latency) {}
