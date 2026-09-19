package com.halerp.backend.onboarding.api.dto;

import com.halerp.backend.shared.validation.*;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
public record OpeningCorrectionRequest(@NotNull LocalDate date,@NotBlank @Size(max=500) @SafeText String reason){}
