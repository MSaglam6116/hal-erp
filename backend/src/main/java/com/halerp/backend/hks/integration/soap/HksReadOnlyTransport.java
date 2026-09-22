package com.halerp.backend.hks.integration.soap;

import com.halerp.backend.hks.integration.contract.HksOperation;
import com.halerp.backend.hks.integration.contract.HksOperationGuard;
import com.halerp.backend.hks.integration.contract.HksService;
import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Autowired;

import java.net.URI;

@Component
public class HksReadOnlyTransport {
    private final HksTransportProperties properties;
    private final HksOperationGuard guard;
    private final HksHttpExchange exchange;

    @Autowired
    public HksReadOnlyTransport(HksTransportProperties properties, HksOperationGuard guard) {
        this(properties, guard, new JdkHksHttpExchange(properties.getConnectTimeout(), properties.getMaxResponseBytes()));
    }

    HksReadOnlyTransport(HksTransportProperties properties, HksOperationGuard guard, HksHttpExchange exchange) {
        this.properties = properties;
        this.guard = guard;
        this.exchange = exchange;
    }

    HksTransportResponse send(HksOperation operation, byte[] body) {
        // This is intentionally duplicated with the client guard: the last component before network I/O owns a guard.
        guard.requireAllowed(operation);
        if (!properties.isEnabled()) {
            throw new HksIntegrationException(HksFailureCategory.TRANSPORT_DISABLED,
                    "HKS network transport is disabled for this deployment");
        }
        URI endpoint = switch (operation.service()) {
            case BILDIRIM -> properties.getBildirimEndpoint();
            case GENEL -> properties.getGenelEndpoint();
            case URUN -> properties.getUrunEndpoint();
        };
        if (!"https".equalsIgnoreCase(endpoint.getScheme())) {
            throw new HksIntegrationException(HksFailureCategory.TLS_ERROR,
                    "HKS production endpoint is not HTTPS");
        }
        return exchange.post(endpoint, operation.soapAction(), body, properties.getReadTimeout());
    }
}
