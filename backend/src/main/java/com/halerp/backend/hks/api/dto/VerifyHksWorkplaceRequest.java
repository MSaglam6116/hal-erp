package com.halerp.backend.hks.api.dto;

import jakarta.validation.constraints.NotBlank;

public record VerifyHksWorkplaceRequest(@NotBlank String tcKimlikVergiNo) {
    @Override public String toString() { return "VerifyHksWorkplaceRequest[REDACTED]"; }
}
