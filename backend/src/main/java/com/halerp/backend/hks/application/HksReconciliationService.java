package com.halerp.backend.hks.application;

import com.halerp.backend.hks.api.dto.HksNotificationResponse;
import com.halerp.backend.hks.application.port.HksQueryGateway;
import com.halerp.backend.hks.domain.*;
import com.halerp.backend.hks.integration.contract.HksOperation;
import com.halerp.backend.hks.integration.security.HksSubmissionPayloadVault;
import com.halerp.backend.shared.security.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Conservative read reconciliation; zero/multiple/conflicting rows never authorize resend. */
@Service
public class HksReconciliationService {
    private final HksReconciliationTransactions transactions;
    private final HksSubmissionPayloadVault vault;
    private final HksQueryGateway reads;
    private final CurrentUser current;

    public HksReconciliationService(HksReconciliationTransactions transactions,
            HksSubmissionPayloadVault vault, HksQueryGateway reads, CurrentUser current) {
        this.transactions = transactions; this.vault = vault; this.reads = reads; this.current = current;
    }

    public HksNotificationResponse reconcile(UUID notificationId) {
        UUID organizationId = current.organizationId();
        UUID actorId = current.userId();
        HksReconciliationTransactions.Snapshot snapshot = transactions.snapshot(organizationId, notificationId);
        HksNotificationPayload payload;
        try {
            payload = vault.open(snapshot.encrypted(), snapshot.payloadHash(), snapshot.payloadSchemaVersion());
        } catch (RuntimeException failure) {
            return transactions.finish(snapshot, actorId, decision(HksReconciliationDecision.CONFLICT_REQUIRES_REVIEW,
                    HksNotificationService.hash("PAYLOAD_UNAVAILABLE:" + notificationId), null, null,
                    "PAYLOAD_UNAVAILABLE", null, null, null, null));
        }
        String uniqueId = payload.uniqueId();
        String criteriaHash = HksNotificationService.hash(uniqueId == null ? "MISSING_UNIQUE_ID:" + notificationId
                : "UNIQUE_ID:" + uniqueId);
        if (uniqueId == null) {
            return transactions.finish(snapshot, actorId, decision(HksReconciliationDecision.MISSING_CORRELATION_REQUIRES_REVIEW,
                    criteriaHash, null, null, null, null, null, null, null));
        }
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException("HKS reconciliation read requires no active database transaction");
        }
        HksQueryGateway.QueryResult result;
        try {
            result = reads.query(new HksQueryGateway.QueryRequest(snapshot.organizationId(), snapshot.accountId(),
                    HksOperation.BILDIRIMCININ_YAPTIGI.operationName(), Map.of("UniqueId", uniqueId)));
        } catch (RuntimeException failure) {
            return transactions.finish(snapshot, actorId, decision(HksReconciliationDecision.QUERY_FAILED_REMAINS_UNKNOWN,
                    criteriaHash, null, null, "READ_QUERY_FAILED", null, null, null, null));
        }
        List<HksQueryGateway.QueryRow> rows = result.rows();
        if (result.truncated() || !result.remoteErrorCodes().isEmpty()) {
            return transactions.finish(snapshot, actorId, decision(HksReconciliationDecision.CONFLICT_REQUIRES_REVIEW,
                    criteriaHash, rows.size(), null, "TRUNCATED_OR_REMOTE_ERROR", null, null, null, null));
        }
        if (rows.isEmpty()) {
            return transactions.finish(snapshot, actorId, decision(HksReconciliationDecision.NO_MATCH_REQUIRES_REVIEW,
                    criteriaHash, 0, null, null, null, null, null, null));
        }
        if (rows.size() != 1) {
            return transactions.finish(snapshot, actorId, decision(HksReconciliationDecision.MULTIPLE_MATCHES_REQUIRES_REVIEW,
                    criteriaHash, rows.size(), null, null, null, null, null, null));
        }
        HksQueryGateway.QueryRow row = rows.getFirst();
        if (!conclusive(payload, row)) {
            return transactions.finish(snapshot, actorId, decision(HksReconciliationDecision.CONFLICT_REQUIRES_REVIEW,
                    criteriaHash, 1, null, "FIELD_MISMATCH", null, null, null, null));
        }
        String kunye = value(row, "KunyeNo");
        String evidenceHash = canonicalRowHash(row);
        return transactions.finish(snapshot, actorId, decision(HksReconciliationDecision.CONFIRMED,
                criteriaHash, 1, HksNotificationService.hash(uniqueId), null,
                uniqueId, kunye, decimal(row, "RusumMiktari"), evidenceHash));
    }

    private static HksReconciliationTransactions.Decision decision(HksReconciliationDecision type,
            String criteriaHash, Integer count, String matchedHash, String failure,
            String uniqueId, String kunye, BigDecimal rusum, String evidenceHash) {
        return new HksReconciliationTransactions.Decision(type, criteriaHash, count, matchedHash, failure,
                uniqueId, kunye, rusum, evidenceHash);
    }

    private static boolean conclusive(HksNotificationPayload payload, HksQueryGateway.QueryRow row) {
        if (!Objects.equals(payload.uniqueId(), value(row, "UniqueId"))
                || !Objects.equals(payload.notificationTypeId(), value(row, "BildirimTuru"))
                || !Objects.equals(payload.goods().productId(), value(row, "MalinKodNo"))
                || !Objects.equals(payload.goods().quantityUnitId(), value(row, "MiktarBirimId"))) return false;
        BigDecimal remoteQuantity = decimal(row, "MalinMiktari");
        if (remoteQuantity == null || payload.goods().quantity().compareTo(remoteQuantity) != 0) return false;
        if (payload.destination() != null) {
            if (payload.destination().documentNumber() != null
                    && !payload.destination().documentNumber().equals(value(row, "BelgeNo"))) return false;
            if (payload.destination().vehiclePlate() != null
                    && !payload.destination().vehiclePlate().equals(value(row, "AracPlakaNo"))) return false;
        }
        return true;
    }

    private static String value(HksQueryGateway.QueryRow row, String field) {
        HksQueryGateway.QueryValue value = row.values().get(field);
        return value == null || value.presence() != HksQueryGateway.ValuePresence.VALUE ? null : value.lexicalValue();
    }
    private static BigDecimal decimal(HksQueryGateway.QueryRow row, String field) {
        HksQueryGateway.QueryValue value = row.values().get(field);
        return value == null ? null : value.decimalValue();
    }
    private static String canonicalRowHash(HksQueryGateway.QueryRow row) {
        StringBuilder canonical = new StringBuilder();
        row.values().entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entry ->
                canonical.append(entry.getKey()).append('=').append(entry.getValue().lexicalValue()).append(';'));
        return HksNotificationService.hash(canonical.toString().getBytes(StandardCharsets.UTF_8));
    }
}
