package com.halerp.backend.commercial.api.dto;

import com.halerp.backend.shared.validation.*;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record CloneCommercialChargeDefinitionRequest(
        @NotBlank @Size(max = 50) String code,
        @NotBlank @Size(max = 150) @SafeText String name,
        @NotNull LocalDate effectiveFrom,
        LocalDate effectiveTo,
        @NotNull Boolean active
) {}
