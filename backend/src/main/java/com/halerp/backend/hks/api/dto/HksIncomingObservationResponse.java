package com.halerp.backend.hks.api.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record HksIncomingObservationResponse(UUID id, UUID accountId, String sourceOperation,
        int observationSequence, UUID supersedesObservationId, String remoteUniqueId, String externalKunyeNo,
        String notificationDateRaw, String vehiclePlate, String documentNumber, String senderName,
        String producerName, String ownerName, String productExternalId, String varietyExternalId,
        String productName, String varietyName, String quantityUnitExternalId, String quantityUnitName,
        BigDecimal declaredQuantity, BigDecimal remainingQuantity, BigDecimal remotePurchasePrice,
        Instant observedAt) {}
