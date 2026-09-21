package com.halerp.backend.hks.api.dto;

import com.halerp.backend.shared.validation.SafeText;
import jakarta.validation.constraints.*;
import java.util.UUID;

public record CreateHksWorkplaceMappingRequest(
        @NotNull UUID accountId,
        @NotNull UUID branchId,
        @NotBlank @Size(max = 80) @SafeText String externalWorkplaceType,
        @NotBlank @Size(max = 200) @SafeText String externalId,
        @Size(max = 250) @SafeText String displayNameSnapshot
) {}
