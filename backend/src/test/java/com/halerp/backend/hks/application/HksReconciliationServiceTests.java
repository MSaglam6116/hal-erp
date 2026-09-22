package com.halerp.backend.hks.application;

import com.halerp.backend.hks.application.port.HksQueryGateway;
import com.halerp.backend.hks.domain.*;
import com.halerp.backend.hks.integration.security.HksSubmissionPayloadVault;
import com.halerp.backend.shared.security.CurrentUser;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class HksReconciliationServiceTests {
    private final HksReconciliationTransactions transactions = mock(HksReconciliationTransactions.class);
    private final HksSubmissionPayloadVault vault = mock(HksSubmissionPayloadVault.class);
    private final HksQueryGateway reads = mock(HksQueryGateway.class);
    private final CurrentUser current = mock(CurrentUser.class);
    private final HksReconciliationService service = new HksReconciliationService(transactions, vault, reads, current);
    private final UUID organizationId = UUID.randomUUID();
    private final UUID accountId = UUID.randomUUID();
    private final UUID notificationId = UUID.randomUUID();

    @Test void exactUniqueIdAndBusinessFactsAreRequiredForConfirmation() {
        setup("opaque-correlation");
        when(reads.query(any())).thenReturn(new HksQueryGateway.QueryResult(List.of(row("opaque-correlation", "1")), false, List.of()));
        service.reconcile(notificationId);
        var decision = decision();
        assertThat(decision.decision()).isEqualTo(HksReconciliationDecision.CONFIRMED);
        assertThat(decision.uniqueId()).isEqualTo("opaque-correlation");
        verify(reads).query(argThat(request -> request.organizationId().equals(organizationId)
                && request.accountId().equals(accountId)
                && "opaque-correlation".equals(request.criteria().get("UniqueId"))));
    }

    @Test void zeroMatchNeverAuthorizesResend() {
        setup("opaque-correlation");
        when(reads.query(any())).thenReturn(new HksQueryGateway.QueryResult(List.of(), false, List.of()));
        service.reconcile(notificationId);
        assertThat(decision().decision()).isEqualTo(HksReconciliationDecision.NO_MATCH_REQUIRES_REVIEW);
    }

    @Test void multipleResultsRequireReviewEvenWhenIdsMatch() {
        setup("opaque-correlation");
        when(reads.query(any())).thenReturn(new HksQueryGateway.QueryResult(List.of(
                row("opaque-correlation", "1"), row("opaque-correlation", "1")), false, List.of()));
        service.reconcile(notificationId);
        assertThat(decision().decision()).isEqualTo(HksReconciliationDecision.MULTIPLE_MATCHES_REQUIRES_REVIEW);
    }

    @Test void conflictingQuantityRequiresReview() {
        setup("opaque-correlation");
        when(reads.query(any())).thenReturn(new HksQueryGateway.QueryResult(List.of(row("opaque-correlation", "2")), false, List.of()));
        service.reconcile(notificationId);
        assertThat(decision().decision()).isEqualTo(HksReconciliationDecision.CONFLICT_REQUIRES_REVIEW);
    }

    @Test void missingUniqueIdNeverCallsRemoteQuery() {
        setup(null);
        service.reconcile(notificationId);
        assertThat(decision().decision()).isEqualTo(HksReconciliationDecision.MISSING_CORRELATION_REQUIRES_REVIEW);
        verifyNoInteractions(reads);
    }

    @Test void readFailureLeavesUnknownAndNeverSends() {
        setup("opaque-correlation");
        when(reads.query(any())).thenThrow(new IllegalStateException("synthetic read failure"));
        service.reconcile(notificationId);
        assertThat(decision().decision()).isEqualTo(HksReconciliationDecision.QUERY_FAILED_REMAINS_UNKNOWN);
    }

    private void setup(String uniqueId) {
        when(current.organizationId()).thenReturn(organizationId);
        when(current.userId()).thenReturn(UUID.randomUUID());
        EncryptedHksSubmissionPayload encrypted = new EncryptedHksSubmissionPayload(new byte[17], new byte[12], (short) 1, 1);
        when(transactions.snapshot(organizationId, notificationId)).thenReturn(new HksReconciliationTransactions.Snapshot(
                organizationId, accountId, notificationId, encrypted, "a".repeat(64), (short) 1));
        when(vault.open(any(), anyString(), anyShort())).thenReturn(new HksNotificationPayload(
                new HksNotificationPayload.Goods(null, null, null, "7", BigDecimal.ONE,
                        null, null, "3", null, null, null, null), "2", null, null, null, null, uniqueId));
    }

    private HksReconciliationTransactions.Decision decision() {
        var captured = org.mockito.ArgumentCaptor.forClass(HksReconciliationTransactions.Decision.class);
        verify(transactions).finish(any(), any(), captured.capture());
        return captured.getValue();
    }

    private static HksQueryGateway.QueryRow row(String uniqueId, String quantity) {
        return new HksQueryGateway.QueryRow("synthetic-row", Map.of(
                "UniqueId", HksQueryGateway.QueryValue.text(uniqueId),
                "BildirimTuru", HksQueryGateway.QueryValue.text("2"),
                "MalinKodNo", HksQueryGateway.QueryValue.text("7"),
                "MiktarBirimId", HksQueryGateway.QueryValue.text("3"),
                "MalinMiktari", HksQueryGateway.QueryValue.decimal(quantity, new BigDecimal(quantity))));
    }
}
