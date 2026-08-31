package com.halerp.backend.onboarding.api.dto;

import com.halerp.backend.onboarding.domain.*;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record ImportRowResponse(UUID id, int rowNumber, Map<String,String> normalizedData,
        ImportRowResult result, ImportDecision decision, UUID matchedEntityId,
        UUID importedEntityId, String message, Instant importedAt) {}
