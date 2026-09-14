package com.halerp.backend.shared.api;

import java.time.Instant;
import java.util.Map;

public record ApiErrorResponse(
        Instant timestamp,
        int status,
        String error,
        String message,
        String path,
        Map<String, String> validationErrors,
        String code,
        Map<String, String> details
) {
    public ApiErrorResponse(Instant timestamp, int status, String error, String message, String path,
                            Map<String, String> validationErrors) {
        this(timestamp, status, error, message, path, validationErrors, null, Map.of());
    }
}
