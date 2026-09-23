package com.halerp.backend.hks.api.dto;

import com.halerp.backend.hks.domain.HksRusumTransactionClassification;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateHksRusumNotificationTypeClassificationRequest(@NotBlank String referenceExternalId,
        @NotNull HksRusumTransactionClassification classification, @Size(max = 500) String notes) {}
