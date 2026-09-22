package com.halerp.backend.hks.api.dto;

import com.halerp.backend.shared.validation.SafeText;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

public record CreateHksAccountRequest(
        @NotBlank @Size(max = 150) @SafeText String label,
        @Size(max = 80) @SafeText String environmentProfile,
        @NotNull @Valid HksCredentialsRequest credentials
) {
    @Override public String toString() { return "CreateHksAccountRequest[label=" + label + ", credentials=REDACTED]"; }
}
