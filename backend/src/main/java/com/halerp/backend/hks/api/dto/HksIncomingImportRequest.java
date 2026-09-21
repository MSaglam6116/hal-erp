package com.halerp.backend.hks.api.dto;

import com.halerp.backend.shared.validation.SafeText;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record HksIncomingImportRequest(
        @NotBlank @Size(max = 100) @SafeText String from,
        @NotBlank @Size(max = 100) @SafeText String to
) {}
