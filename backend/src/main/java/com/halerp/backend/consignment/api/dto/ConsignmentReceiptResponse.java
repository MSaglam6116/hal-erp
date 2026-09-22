package com.halerp.backend.consignment.api.dto;

import com.halerp.backend.consignment.domain.ConsignmentReceiptStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record ConsignmentReceiptResponse(
        UUID id, UUID organizationId, UUID companyId, UUID branchId, UUID producerId,
        String receiptNumber, LocalDate receiptDate, ConsignmentReceiptStatus status, String notes,
        UUID createdByUserId, UUID completedByUserId, Instant completedAt,
        UUID reversedByUserId, Instant reversedAt, String reversalReason,
        Instant createdAt, Instant updatedAt, List<ConsignmentReceiptItemResponse> items
) {}
