package com.halerp.backend.hks.integration.security;

public record HksCredentials(String username, String password, String servicePassword) {
    public HksCredentials {
        if (blank(username) || blank(password) || blank(servicePassword)) {
            throw new IllegalArgumentException("All HKS credentials are required");
        }
    }
    private static boolean blank(String value) { return value == null || value.isBlank(); }
    @Override public String toString() { return "HksCredentials[REDACTED]"; }
}
