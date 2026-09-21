package com.halerp.backend.hks.api.dto;

import com.halerp.backend.hks.domain.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record InboundShipmentLineResponse(UUID id, UUID sourceObservationId, String externalKunyeNo,
        String remoteProductId, String remoteVarietyId, String remoteQuantityUnitId,
        UUID productId, InboundResolutionStatus productResolutionStatus, BigDecimal declaredQuantity,
        String declaredUnit, BigDecimal measuredGrossWeight, BigDecimal measuredTareWeight,
        BigDecimal measuredNetWeight, BigDecimal acceptedQuantity, BigDecimal rejectedQuantity,
        BigDecimal missingQuantity, BigDecimal excessQuantity, BigDecimal discrepancyQuantity,
        InboundDiscrepancyReason discrepancyReason, String verificationNote,
        InboundVerificationStatus verificationStatus, Instant verifiedAt) {}
