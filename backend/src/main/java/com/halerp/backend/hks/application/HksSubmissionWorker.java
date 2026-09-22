package com.halerp.backend.hks.application;

import com.halerp.backend.hks.application.port.HksCommandGateway;
import com.halerp.backend.hks.domain.HksDeliveryCertainty;
import com.halerp.backend.hks.domain.HksNotificationPayload;
import com.halerp.backend.hks.domain.HksSubmissionOutcome;
import com.halerp.backend.hks.integration.security.HksSubmissionPayloadVault;
import com.halerp.backend.hks.integration.soap.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** Orchestrates short committed DB steps around a network exchange with no open DB transaction. */
@Service
public class HksSubmissionWorker {
    private final HksDispatchTransactions transactions;
    private final HksSubmissionPayloadVault payloadVault;
    private final HksCommandGateway commands;
    private final HksWriteProperties writes;
    private final HksTransportProperties transport;

    public HksSubmissionWorker(HksDispatchTransactions transactions, HksSubmissionPayloadVault payloadVault,
            HksCommandGateway commands, HksWriteProperties writes, HksTransportProperties transport) {
        this.transactions = transactions; this.payloadVault = payloadVault; this.commands = commands;
        this.writes = writes; this.transport = transport;
    }

    public int pollOnce() {
        if (!writes.isDispatchEnabled() || !transport.isEnabled()) return 0;
        transactions.recoverExpired();
        int processed = 0;
        for (HksDispatchTransactions.Claim claim : transactions.claimEligible()) {
            HksDispatchTransactions.DispatchSnapshot snapshot = transactions.prepare(claim);
            if (snapshot == null) continue;
            HksNotificationPayload payload;
            try {
                payload = payloadVault.open(snapshot.encrypted(), snapshot.payloadHash(), snapshot.payloadSchemaVersion());
            } catch (RuntimeException failure) {
                transactions.failBeforeDispatch(claim, "PAYLOAD_AUTHENTICATION_FAILED");
                continue;
            }
            if (!transactions.markDispatchStarted(claim)) continue;
            try {
                if (TransactionSynchronizationManager.isActualTransactionActive()) {
                    throw new IllegalStateException("HKS command network call requires no active database transaction");
                }
                HksCommandGateway.CommandResult result = commands.submit(HksCommandGateway.CommandRequest.one(
                        claim.organizationId(), claim.accountId(), claim.notificationId(), payload));
                transactions.finishResult(claim, result);
            } catch (HksWriteException failure) {
                transactions.finishFailure(claim, failure);
            } catch (RuntimeException failure) {
                // After the durable dispatch marker, an unclassified failure is always uncertain.
                transactions.finishFailure(claim, new HksWriteException(HksDeliveryCertainty.MAY_HAVE_BEEN_SENT,
                        HksSubmissionOutcome.DATA_QUALITY_ERROR, "HKS write outcome is not conclusive"));
            }
            processed++;
        }
        return processed;
    }
}
