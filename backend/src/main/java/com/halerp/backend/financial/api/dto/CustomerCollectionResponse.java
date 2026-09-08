package com.halerp.backend.financial.api.dto;

import com.halerp.backend.financial.domain.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.UUID;

public record CustomerCollectionResponse(UUID id, String businessNumber, UUID organizationId, UUID companyId, UUID branchId,
        UUID customerId, UUID treasuryAccountId, String treasuryAccountCode, String treasuryAccountName,
        BigDecimal amount, LocalDate collectionDate, PaymentMethod paymentMethod,
        String referenceNumber, String notes, FinancialTransactionStatus status, Instant createdAt, Instant updatedAt) {}
