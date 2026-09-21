package com.halerp.backend.hks.api.dto;

import com.halerp.backend.hks.domain.*;
import java.time.Instant;
import java.util.*;

public record InboundShipmentDraftResponse(UUID id, UUID accountId, UUID branchId,
        UUID workplaceMappingId, UUID producerId, InboundShipmentStatus status, String vehiclePlate,
        String documentNumber, String notificationDateRaw, String senderSummary,
        InboundResolutionStatus partyResolutionStatus, InboundResolutionStatus workplaceResolutionStatus,
        boolean ambiguousGrouping, boolean remoteChangedAfterVerification, InboundReceiptType convertedReceiptType,
        UUID convertedReceiptId, Instant convertedAt, Instant verifiedAt, Instant createdAt,
        List<UUID> sourceObservationIds, List<InboundShipmentLineResponse> lines) {
    public InboundShipmentDraftResponse {
        sourceObservationIds = List.copyOf(sourceObservationIds);
        lines = List.copyOf(lines);
    }
}
