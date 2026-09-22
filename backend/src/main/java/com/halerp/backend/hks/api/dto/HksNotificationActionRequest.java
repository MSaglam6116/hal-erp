package com.halerp.backend.hks.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record HksNotificationActionRequest(@NotBlank @Size(max = 500) String reason) {}
