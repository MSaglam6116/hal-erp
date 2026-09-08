package com.halerp.backend.platform.application;

import org.springframework.http.HttpStatus;

public class PlatformCatalogException extends RuntimeException {
    private final HttpStatus status;
    public PlatformCatalogException(HttpStatus status, String message) { super(message); this.status = status; }
    public HttpStatus getStatus() { return status; }
}
