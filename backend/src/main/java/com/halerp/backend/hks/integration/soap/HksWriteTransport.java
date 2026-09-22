package com.halerp.backend.hks.integration.soap;

import com.halerp.backend.hks.domain.HksDeliveryCertainty;
import com.halerp.backend.hks.domain.HksSubmissionOutcome;
import com.halerp.backend.hks.integration.contract.HksOperation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.net.URI;
import java.util.List;

@Component
public class HksWriteTransport {
    private final HksTransportProperties transportProperties;
    private final HksWriteProperties writeProperties;
    private final HksWriteOperationGuard guard;
    private final HksWriteHttpExchange exchange;

    @Autowired
    public HksWriteTransport(HksTransportProperties transportProperties, HksWriteProperties writeProperties,
                             HksWriteOperationGuard guard) {
        this(transportProperties, writeProperties, guard,
                new JdkHksWriteHttpExchange(transportProperties.getConnectTimeout(), transportProperties.getMaxResponseBytes()));
    }

    HksWriteTransport(HksTransportProperties transportProperties, HksWriteProperties writeProperties,
                      HksWriteOperationGuard guard, HksWriteHttpExchange exchange) {
        this.transportProperties = transportProperties; this.writeProperties = writeProperties;
        this.guard = guard; this.exchange = exchange;
    }

    HksTransportResponse send(HksOperation operation, byte[] body) {
        guard.requireAllowed(operation);
        if (!writeProperties.isDispatchEnabled()) {
            throw new HksWriteException(HksDeliveryCertainty.NOT_SENT, HksSubmissionOutcome.CONNECTION_FAILURE,
                    "HKS write dispatch is disabled");
        }
        if (!transportProperties.isEnabled()) {
            throw new HksWriteException(HksDeliveryCertainty.NOT_SENT, HksSubmissionOutcome.CONNECTION_FAILURE,
                    "HKS network transport is disabled");
        }
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new HksWriteException(HksDeliveryCertainty.NOT_SENT, HksSubmissionOutcome.DATA_QUALITY_ERROR,
                    "HKS network writes are prohibited inside a database transaction");
        }
        URI endpoint = transportProperties.getBildirimEndpoint();
        if (!"https".equalsIgnoreCase(endpoint.getScheme())) {
            throw new HksWriteException(HksDeliveryCertainty.NOT_SENT, HksSubmissionOutcome.TLS_ERROR,
                    "HKS write endpoint is not HTTPS", null, List.of(), null);
        }
        return exchange.post(endpoint, operation.soapAction(), body, transportProperties.getReadTimeout());
    }
}
