package com.halerp.backend.hks.api.dto;

import com.halerp.backend.hks.domain.HksAccountMode;
import jakarta.validation.constraints.NotNull;

/**
 * {@code currentPassword} is required only when {@code mode} is {@code READ_WRITE} (checked in the service, not
 * here, since the requirement depends on the target value); switching back to {@code READ_ONLY} needs no confirmation.
 */
public record UpdateHksAccountModeRequest(@NotNull HksAccountMode mode, String currentPassword) {}
