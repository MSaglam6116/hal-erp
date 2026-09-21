package com.halerp.backend.hks.api.dto;

import com.halerp.backend.hks.domain.HksAccountMode;
import jakarta.validation.constraints.NotNull;

public record UpdateHksAccountModeRequest(@NotNull HksAccountMode mode) {}
