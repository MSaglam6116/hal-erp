package com.halerp.backend.shared.security;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SecurityConfigSecretTests {
    private final SecurityConfig config = new SecurityConfig();

    @Test
    void rejectsDocumentedPlaceholderAndAcceptsNonPlaceholderSecret() {
        assertThatThrownBy(() -> config.jwtSecretKey(
                new JwtProperties("CHANGE_ME_MINIMUM_32_RANDOM_BYTES", 60)))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("non-placeholder");
        assertThatCode(() -> config.jwtSecretKey(
                new JwtProperties("0123456789abcdef0123456789abcdef", 60))).doesNotThrowAnyException();
    }
}
