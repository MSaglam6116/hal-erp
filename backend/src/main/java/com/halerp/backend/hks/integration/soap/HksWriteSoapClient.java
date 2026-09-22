package com.halerp.backend.hks.integration.soap;

import com.halerp.backend.hks.application.port.HksCommandGateway;
import com.halerp.backend.hks.domain.HksAccount;
import com.halerp.backend.hks.domain.HksAccountMode;
import com.halerp.backend.hks.domain.HksDeliveryCertainty;
import com.halerp.backend.hks.domain.HksSubmissionOutcome;
import com.halerp.backend.hks.integration.contract.HksOperation;
import com.halerp.backend.hks.integration.security.HksCredentialVault;
import com.halerp.backend.hks.integration.security.HksCredentials;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;

@Component
public class HksWriteSoapClient {
    private final HksWriteOperationGuard guard;
    private final HksCredentialVault credentialVault;
    private final HksWriteTransport transport;
    private final HksWriteProperties writeProperties;
    private final HksSoapEnvelopeWriter writer = new HksSoapEnvelopeWriter();
    private final HksBildirimKaydetRequestMapper mapper = new HksBildirimKaydetRequestMapper();
    private final HksBildirimKaydetResponseParser parser = new HksBildirimKaydetResponseParser();

    public HksWriteSoapClient(HksWriteOperationGuard guard, HksCredentialVault credentialVault,
                              HksWriteTransport transport, HksWriteProperties writeProperties) {
        this.guard = guard; this.credentialVault = credentialVault; this.transport = transport;
        this.writeProperties = writeProperties;
    }

    public HksCommandGateway.CommandResult submit(HksAccount account, HksCommandGateway.CommandRequest command) {
        guard.requireAllowed(HksOperation.BILDIRIM_KAYDET);
        if (!account.isEnabled()) throw local(HksSubmissionOutcome.AUTHENTICATION_FAILURE, "HKS account is disabled");
        if (account.getAccountMode() != HksAccountMode.READ_WRITE) {
            throw local(HksSubmissionOutcome.AUTHENTICATION_FAILURE, "READ_ONLY HKS accounts cannot perform writes");
        }
        if (!writeProperties.isDispatchEnabled()) {
            throw local(HksSubmissionOutcome.CONNECTION_FAILURE, "HKS write dispatch is disabled");
        }
        HksCredentials credentials = credentialVault.open(account.encryptedCredentials());
        HksSoapRequest request = mapper.map(command.items());
        byte[] envelope = writer.write(request, credentials);
        try {
            HksTransportResponse response = transport.send(HksOperation.BILDIRIM_KAYDET, envelope);
            int status = response.statusCode();
            if (status == 401 || status == 403) {
                throw new HksWriteException(HksDeliveryCertainty.RESPONSE_RECEIVED,
                        HksSubmissionOutcome.AUTHENTICATION_FAILURE, "HKS rejected write authentication",
                        status, List.of(), null);
            }
            if (status >= 500) {
                throw new HksWriteException(HksDeliveryCertainty.MAY_HAVE_BEEN_SENT,
                        HksSubmissionOutcome.HTTP_ERROR, "HKS write returned an inconclusive server error",
                        status, List.of(), null);
            }
            if (status < 200 || status >= 300) {
                throw new HksWriteException(HksDeliveryCertainty.RESPONSE_RECEIVED,
                        HksSubmissionOutcome.HTTP_ERROR, "HKS rejected the HTTP write request",
                        status, List.of(), null);
            }
            return parser.parse(response.body(), status);
        } finally {
            Arrays.fill(envelope, (byte) 0);
        }
    }

    private static HksWriteException local(HksSubmissionOutcome outcome, String message) {
        return new HksWriteException(HksDeliveryCertainty.NOT_SENT, outcome, message);
    }
}
