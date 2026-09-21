package com.halerp.backend.hks.integration.soap;

import com.halerp.backend.hks.domain.HksAccount;
import com.halerp.backend.hks.domain.HksAccountMode;
import com.halerp.backend.hks.integration.contract.HksOperationGuard;
import com.halerp.backend.hks.integration.security.HksCredentialVault;
import com.halerp.backend.hks.integration.security.HksCredentials;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
public class HksReadOnlySoapClient {
    private final HksOperationGuard guard;
    private final HksCredentialVault credentialVault;
    private final HksReadOnlyTransport transport;
    private final HksSoapEnvelopeWriter writer = new HksSoapEnvelopeWriter();
    private final HksSoapResponseParser parser;

    public HksReadOnlySoapClient(HksOperationGuard guard, HksCredentialVault credentialVault,
                                 HksReadOnlyTransport transport, HksTransportProperties properties) {
        this.guard = guard;
        this.credentialVault = credentialVault;
        this.transport = transport;
        this.parser = new HksSoapResponseParser(properties.getMaxResultItems());
    }

    public HksSoapResponse invoke(HksAccount account, HksSoapRequest request) {
        guard.requireAllowed(request.operation());
        if (!account.isEnabled()) {
            throw new HksIntegrationException(HksFailureCategory.AUTHENTICATION_FAILURE,
                    "HKS account is disabled");
        }
        if (account.getAccountMode() != HksAccountMode.READ_ONLY) {
            throw new HksIntegrationException(HksFailureCategory.AUTHENTICATION_FAILURE,
                    "Phase 2 reads require an HKS account in READ_ONLY mode");
        }
        HksCredentials credentials = credentialVault.open(account.encryptedCredentials());
        byte[] envelope = writer.write(request, credentials);
        try {
            HksTransportResponse response = transport.send(request.operation(), envelope);
            if (response.statusCode() == 401 || response.statusCode() == 403) {
                throw new HksIntegrationException(HksFailureCategory.AUTHENTICATION_FAILURE,
                        "HKS rejected account authentication");
            }
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new HksIntegrationException(HksFailureCategory.HTTP_ERROR,
                        "HKS returned HTTP status " + response.statusCode());
            }
            return parser.parse(request.operation(), response.body(), response.latency());
        } finally {
            java.util.Arrays.fill(envelope, (byte) 0);
        }
    }
}
