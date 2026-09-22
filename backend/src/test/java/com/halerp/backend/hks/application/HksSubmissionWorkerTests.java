package com.halerp.backend.hks.application;

import com.halerp.backend.hks.application.port.HksCommandGateway;
import com.halerp.backend.hks.domain.*;
import com.halerp.backend.hks.integration.security.HksSubmissionPayloadVault;
import com.halerp.backend.hks.integration.soap.*;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class HksSubmissionWorkerTests {
    private final HksDispatchTransactions transactions = mock(HksDispatchTransactions.class);
    private final HksSubmissionPayloadVault vault = mock(HksSubmissionPayloadVault.class);
    private final HksCommandGateway gateway = mock(HksCommandGateway.class);
    private final HksWriteProperties writes = new HksWriteProperties();
    private final HksTransportProperties transport = new HksTransportProperties();
    private final HksSubmissionWorker worker = new HksSubmissionWorker(transactions, vault, gateway, writes, transport);
    private final HksDispatchTransactions.Claim claim = new HksDispatchTransactions.Claim(
            UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), 1, UUID.randomUUID(), "test-worker");

    @Test void disabledSwitchOrTransportLeavesDurableQueueUntouched() {
        assertThat(worker.pollOnce()).isZero();
        verifyNoInteractions(transactions, vault, gateway);
        writes.setDispatchEnabled(true);
        assertThat(worker.pollOnce()).isZero();
        verifyNoInteractions(transactions, vault, gateway);
    }

    @Test void successfulSubmissionOccursOnlyAfterDispatchMarkerAndOutsideTransaction() {
        setup();
        AtomicInteger calls = new AtomicInteger();
        when(gateway.submit(any())).thenAnswer(invocation -> {
            assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
            assertThat(calls.incrementAndGet()).isEqualTo(1);
            verify(transactions).markDispatchStarted(claim);
            HksCommandGateway.CommandRequest request = invocation.getArgument(0);
            assertThat(request.items()).hasSize(1);
            assertThat(request.organizationId()).isEqualTo(claim.organizationId());
            return new HksCommandGateway.CommandResult(true, "0", List.of(), "0", "opaque",
                    "900001", new BigDecimal("0.10"), "hash", 200);
        });
        assertThat(worker.pollOnce()).isEqualTo(1);
        assertThat(calls).hasValue(1);
        verify(transactions).finishResult(eq(claim), any());
        verify(transactions, never()).finishFailure(any(), any());
    }

    @Test void uncertainGatewayFailureIsFinalizedWithoutSecondSend() {
        setup();
        when(gateway.submit(any())).thenThrow(new HksWriteException(HksDeliveryCertainty.MAY_HAVE_BEEN_SENT,
                HksSubmissionOutcome.TIMEOUT, "synthetic timeout"));
        assertThat(worker.pollOnce()).isEqualTo(1);
        verify(transactions).finishFailure(eq(claim), argThat(error ->
                error.deliveryCertainty() == HksDeliveryCertainty.MAY_HAVE_BEEN_SENT));
        verify(gateway, times(1)).submit(any());
    }

    @Test void payloadAuthenticationFailureNeverMarksDispatchOrCallsNetwork() {
        setup();
        when(vault.open(any(), anyString(), anyShort())).thenThrow(new IllegalStateException("synthetic tamper"));
        assertThat(worker.pollOnce()).isZero();
        verify(transactions).failBeforeDispatch(claim, "PAYLOAD_AUTHENTICATION_FAILED");
        verify(transactions, never()).markDispatchStarted(any());
        verifyNoInteractions(gateway);
    }

    private void setup() {
        writes.setDispatchEnabled(true);
        transport.setEnabled(true);
        EncryptedHksSubmissionPayload encrypted = new EncryptedHksSubmissionPayload(new byte[17], new byte[12], (short) 1, 1);
        when(transactions.claimEligible()).thenReturn(List.of(claim));
        when(transactions.prepare(claim)).thenReturn(new HksDispatchTransactions.DispatchSnapshot(claim,
                encrypted, "a".repeat(64), (short) 1));
        when(vault.open(any(), anyString(), anyShort())).thenReturn(new HksNotificationPayload(
                new HksNotificationPayload.Goods(null, null, null, "1", BigDecimal.ONE,
                        null, null, "2", null, null, null, null), "3", null, null, null, null, null));
        when(transactions.markDispatchStarted(claim)).thenReturn(true);
    }
}
