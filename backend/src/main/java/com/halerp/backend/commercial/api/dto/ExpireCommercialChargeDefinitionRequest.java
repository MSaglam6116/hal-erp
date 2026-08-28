package com.halerp.backend.commercial.api.dto;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public record ExpireCommercialChargeDefinitionRequest(@NotNull LocalDate effectiveTo) {}
