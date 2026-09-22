package com.halerp.backend.hks.api.dto;

import com.halerp.backend.shared.validation.SafeText;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateHksAccountRequest(
        @NotBlank @Size(max = 150) @SafeText String label,
        @Size(max = 80) @SafeText String environmentProfile
) {}
