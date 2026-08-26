package com.halerp.backend.shared.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("halerp.security.jwt")
public record JwtProperties(String secret, long expirationMinutes) {}
