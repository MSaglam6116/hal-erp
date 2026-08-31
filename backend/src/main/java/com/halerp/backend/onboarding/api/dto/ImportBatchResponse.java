package com.halerp.backend.onboarding.api.dto;

import com.halerp.backend.onboarding.domain.*;
import java.time.*;
import java.util.UUID;

public record ImportBatchResponse(UUID id, ImportType importType, String originalFilename,
        ImportBatchStatus status, LocalDate adoptionDate, UUID createdByUserId, String createdByUsername,
        Instant createdAt, Instant validatedAt, Instant completedAt, int totalRowCount,
        int validRowCount, int invalidRowCount, int importedRowCount, int skippedRowCount,
        String failureMessage) {}
