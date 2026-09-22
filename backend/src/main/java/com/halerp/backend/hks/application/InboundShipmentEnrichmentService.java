package com.halerp.backend.hks.application;

import com.halerp.backend.hks.api.dto.HksReadQueryResponse;
import com.halerp.backend.hks.api.dto.InboundShipmentDraftResponse;
import com.halerp.backend.hks.domain.HksIncomingSourceRole;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class InboundShipmentEnrichmentService {
    private final InboundShipmentWorkflowService workflow;
    private final HksReadQueryService queries;
    private final HksIncomingObservationWriter writer;

    public InboundShipmentEnrichmentService(InboundShipmentWorkflowService workflow,
            HksReadQueryService queries, HksIncomingObservationWriter writer) {
        this.workflow = workflow;
        this.queries = queries;
        this.writer = writer;
    }

    /** The remote read finishes before the local attachment transaction begins. */
    public InboundShipmentDraftResponse enrichBulkKunye(UUID draftId) {
        var context = workflow.enrichmentContext(draftId);
        HksReadQueryResponse remote = queries.query(context.accountId(), HksReadQueryType.BULK_KUNYE,
                contextCriteria(context));
        var persisted = writer.persist(context.accountId(), HksReadQueryType.BULK_KUNYE.operation().operationName(),
                HksIncomingSourceRole.TOPLU_KUNYE, remote.rows());
        return workflow.attachEnrichment(draftId, persisted, HksIncomingSourceRole.TOPLU_KUNYE);
    }

    public InboundShipmentDraftResponse enrichNotificationLabel(UUID draftId) {
        var context = workflow.enrichmentContext(draftId);
        HksReadQueryResponse remote = queries.query(context.accountId(), HksReadQueryType.NOTIFICATION_LABEL,
                contextCriteria(context));
        var persisted = writer.persist(context.accountId(), HksReadQueryType.NOTIFICATION_LABEL.operation().operationName(),
                HksIncomingSourceRole.BILDIRIM_ETIKET, remote.rows());
        return workflow.attachEnrichment(draftId, persisted, HksIncomingSourceRole.BILDIRIM_ETIKET);
    }

    private static Map<String, String> contextCriteria(InboundShipmentWorkflowService.EnrichmentContext context) {
        Map<String, String> criteria = new LinkedHashMap<>();
        if (context.vehiclePlate() != null) criteria.put("AracPlakaNo", context.vehiclePlate());
        if (context.documentNumber() != null) criteria.put("BelgeNo", context.documentNumber());
        if (context.notificationDateRaw() != null) criteria.put("BildirimTarihi", context.notificationDateRaw());
        return criteria;
    }
}
