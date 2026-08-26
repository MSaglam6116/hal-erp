package com.halerp.backend.shared.api;

import com.halerp.backend.organization.application.BranchNotFoundException;
import com.halerp.backend.organization.application.CompanyNotFoundException;
import com.halerp.backend.organization.application.DuplicateBranchCodeException;
import com.halerp.backend.organization.application.DuplicateOrganizationCodeException;
import com.halerp.backend.organization.application.OrganizationNotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler({
            OrganizationNotFoundException.class,
            CompanyNotFoundException.class,
            BranchNotFoundException.class
    })
    public ResponseEntity<ApiErrorResponse> handleNotFound(RuntimeException exception,
                                                            HttpServletRequest request) {
        return response(HttpStatus.NOT_FOUND, exception.getMessage(), request, Map.of());
    }

    @ExceptionHandler({
            DuplicateOrganizationCodeException.class,
            DuplicateBranchCodeException.class
    })
    public ResponseEntity<ApiErrorResponse> handleDuplicateCode(RuntimeException exception,
                                                                 HttpServletRequest request) {
        return response(HttpStatus.CONFLICT, exception.getMessage(), request, Map.of());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorResponse> handleValidation(MethodArgumentNotValidException exception,
                                                              HttpServletRequest request) {
        Map<String, String> errors = new LinkedHashMap<>();
        exception.getBindingResult().getFieldErrors().forEach(error ->
                errors.putIfAbsent(error.getField(), error.getDefaultMessage()));
        return response(HttpStatus.BAD_REQUEST, "Request validation failed", request, errors);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException exception,
                                                                HttpServletRequest request) {
        return response(HttpStatus.BAD_REQUEST,
                "Invalid value for " + exception.getName(), request, Map.of());
    }

    private static ResponseEntity<ApiErrorResponse> response(HttpStatus status, String message,
                                                              HttpServletRequest request,
                                                              Map<String, String> validationErrors) {
        ApiErrorResponse body = new ApiErrorResponse(
                Instant.now(), status.value(), status.getReasonPhrase(), message,
                request.getRequestURI(), validationErrors);
        return ResponseEntity.status(status).body(body);
    }
}
