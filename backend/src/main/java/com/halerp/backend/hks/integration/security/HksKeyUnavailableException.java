package com.halerp.backend.hks.integration.security;

public class HksKeyUnavailableException extends RuntimeException {
    public HksKeyUnavailableException() { super("HKS credential encryption key is unavailable or invalid"); }
}
