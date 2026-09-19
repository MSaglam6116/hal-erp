package com.halerp.backend.shared.api;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Uniform error body. {@code validationErrors} (field to message) is kept for existing clients;
 * {@code fieldErrors} carries the same information as {code, field, message} entries.
 */
public record ApiErrorResponse(
        Instant timestamp,
        int status,
        String error,
        String message,
        String path,
        Map<String, String> validationErrors,
        String code,
        Map<String, String> details,
        List<FieldError> fieldErrors
) {
    public record FieldError(String code, String field, String message) {}

    public ApiErrorResponse(Instant timestamp, int status, String error, String message, String path,
                            Map<String, String> validationErrors, String code, Map<String, String> details) {
        this(timestamp, status, error, message, path, validationErrors, code, details, List.of());
    }

    public ApiErrorResponse(Instant timestamp, int status, String error, String message, String path,
                            Map<String, String> validationErrors) {
        this(timestamp, status, error, message, path, validationErrors, null, Map.of(), List.of());
    }
}
