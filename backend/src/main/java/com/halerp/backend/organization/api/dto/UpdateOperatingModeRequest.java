package com.halerp.backend.organization.api.dto;

import com.halerp.backend.organization.domain.BusinessMode;
import com.halerp.backend.organization.domain.OperatingModePolicy;
import jakarta.validation.constraints.NotNull;

public record UpdateOperatingModeRequest(
        @NotNull OperatingModePolicy policy,
        @NotNull BusinessMode defaultMode
) {}
