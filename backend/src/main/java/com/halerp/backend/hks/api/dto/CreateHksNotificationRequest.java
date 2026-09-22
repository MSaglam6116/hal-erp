package com.halerp.backend.hks.api.dto;

import com.halerp.backend.hks.domain.HksNotificationPayload;
import com.halerp.backend.hks.domain.HksNotificationSourceType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.util.UUID;

public record CreateHksNotificationRequest(
        @NotNull UUID accountId,
        @NotNull HksNotificationSourceType sourceType,
        @NotNull UUID sourceId,
        @Positive int commandVersion,
        @NotNull UUID productMappingId,
        UUID workplaceMappingId,
        UUID predecessorNotificationId,
        @NotNull HksNotificationPayload payload) {}
