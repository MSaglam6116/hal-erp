package com.halerp.backend.auth.api.dto;

import java.time.Instant;

public record LoginResponse(String accessToken, String tokenType, Instant expiresAt,
                            com.halerp.backend.shared.security.AccountType accountType) {}
