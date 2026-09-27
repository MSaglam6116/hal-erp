package com.halerp.backend.einvoice.integration.soap;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.net.URI;

@Component
class IzibizTransport {
    private final IzibizTransportProperties properties;
    private final IzibizHttpExchange exchange;

    @Autowired
    IzibizTransport(IzibizTransportProperties properties) {
        this(properties, new JdkIzibizHttpExchange(properties.getConnectTimeout(), properties.getMaxResponseBytes()));
    }
    IzibizTransport(IzibizTransportProperties properties, IzibizHttpExchange exchange) {
        this.properties = properties;
        this.exchange = exchange;
    }

    IzibizTransportResponse send(IzibizService service, byte[] body) {
        if (!properties.isEnabled()) {
            throw new IzibizIntegrationException(IzibizFailureCategory.TRANSPORT_DISABLED,
                    "Izibiz network transport is disabled for this deployment");
        }
        URI endpoint = switch (service) {
            case AUTHENTICATION -> properties.getAuthenticationEndpoint();
            case EINVOICE -> properties.getEinvoiceEndpoint();
            case EARCHIVE -> properties.getEarchiveEndpoint();
        };
        if (!"https".equalsIgnoreCase(endpoint.getScheme())) {
            throw new IzibizIntegrationException(IzibizFailureCategory.TLS_ERROR, "Izibiz endpoint is not HTTPS");
        }
        return exchange.post(endpoint, body, properties.getReadTimeout());
    }
}
