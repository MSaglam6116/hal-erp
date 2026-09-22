package com.halerp.backend.hks.api.dto;

import com.halerp.backend.hks.domain.HksWorkplaceVerificationStatus;
import com.halerp.backend.hks.domain.HksRemoteVerificationStatus;
import java.time.Instant;
import java.util.UUID;

public record HksWorkplaceMappingResponse(
        UUID id, UUID organizationId, UUID accountId, UUID branchId,
        String externalWorkplaceType, String externalId, String displayNameSnapshot,
        HksWorkplaceVerificationStatus verificationStatus, boolean active,
        Instant verifiedAt, UUID verifiedByUserId, Instant createdAt, Instant updatedAt
        , HksRemoteVerificationStatus remoteVerificationStatus, String remoteDisplayNameSnapshot,
        Instant remotelyObservedAt, Instant lastRemoteVerifiedAt
) {}
