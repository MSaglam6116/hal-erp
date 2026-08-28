package com.halerp.backend.user.api.dto;

import jakarta.validation.constraints.*;

public record ResetPasswordRequest(@NotBlank @Size(min = 8, max = 64) String newPassword) {}
