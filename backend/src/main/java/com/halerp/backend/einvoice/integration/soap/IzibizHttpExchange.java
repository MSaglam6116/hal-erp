package com.halerp.backend.einvoice.integration.soap;

import java.net.URI;
import java.time.Duration;

interface IzibizHttpExchange {
    IzibizTransportResponse post(URI endpoint, byte[] requestBody, Duration timeout);
}
