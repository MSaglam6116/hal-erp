package com.halerp.backend.hks.application;

import com.halerp.backend.hks.api.dto.*;
import com.halerp.backend.hks.domain.HksIncomingSourceRole;
import com.halerp.backend.hks.persistence.HksIncomingObservationRepository;
import com.halerp.backend.hks.persistence.HksAccountRepository;
import com.halerp.backend.shared.security.CurrentUser;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class HksIncomingImportService {
    private final HksReadQueryService queries;
    private final HksIncomingObservationWriter writer;
    private final HksIncomingObservationRepository observations;
    private final HksAccountRepository accounts;
    private final CurrentUser currentUser;

    public HksIncomingImportService(HksReadQueryService queries, HksIncomingObservationWriter writer,
            HksIncomingObservationRepository observations, HksAccountRepository accounts, CurrentUser currentUser) {
        this.queries = queries;
        this.writer = writer;
        this.observations = observations;
        this.accounts = accounts;
        this.currentUser = currentUser;
    }

    /** Network read completes before the writer opens its local database transaction. */
    public HksIncomingImportResponse importIncoming(UUID accountId, HksIncomingImportRequest request) {
        HksReadQueryResponse remote = queries.query(accountId, HksReadQueryType.INCOMING_NOTIFICATIONS,
                Map.of("BaslangicTarihi", request.from(), "BitisTarihi", request.to()));
        var saved = writer.persist(accountId, HksReadQueryType.INCOMING_NOTIFICATIONS.operation().operationName(),
                HksIncomingSourceRole.PRIMARY, remote.rows());
        return new HksIncomingImportResponse(remote.rows().size(), saved.newCount(), saved.replayCount(),
                saved.changedCount(), remote.truncated(), saved.observations().stream().map(o -> o.getId()).toList());
    }

    @Transactional(readOnly = true)
    public List<HksIncomingObservationResponse> list(UUID accountId, int limit) {
        if (!accounts.existsByIdAndOrganizationId(accountId, currentUser.organizationId())) {
            throw new HksResourceNotFoundException();
        }
        int safeLimit = Math.min(Math.max(limit, 1), 500);
        return observations.findAllByOrganizationIdAndAccountIdOrderByObservedAtDescIdDesc(
                currentUser.organizationId(), accountId, PageRequest.of(0, safeLimit)).stream()
                .map(HksIncomingImportService::response).toList();
    }

    static HksIncomingObservationResponse response(com.halerp.backend.hks.domain.HksIncomingObservation o) {
        return new HksIncomingObservationResponse(o.getId(), o.getAccount().getId(), o.getSourceOperation(),
                o.getObservationSequence(), o.getSupersedes() == null ? null : o.getSupersedes().getId(),
                o.getRemoteUniqueId(), o.getExternalKunyeNo(), o.getNotificationDateRaw(), o.getVehiclePlate(),
                o.getDocumentNumber(), o.getSenderName(), o.getProducerName(), o.getOwnerName(),
                o.getProductExternalId(), o.getVarietyExternalId(), o.getProductName(), o.getVarietyName(),
                o.getQuantityUnitExternalId(), o.getQuantityUnitName(), o.getDeclaredQuantity(),
                o.getRemainingQuantity(), o.getRemotePurchasePrice(), o.getObservedAt());
    }
}
