package com.halerp.backend.organization.api.dto;

import jakarta.validation.constraints.NotNull;

public record UpdateActiveRequest(@NotNull Boolean active) {
}
