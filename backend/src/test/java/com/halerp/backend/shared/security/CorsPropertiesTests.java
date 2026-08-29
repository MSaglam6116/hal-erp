package com.halerp.backend.shared.security;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.cors.CorsConfiguration;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CorsPropertiesTests {

    @Test
    void parsesTrimsDeduplicatesAndIgnoresBlankOrigins() {
        CorsProperties properties = new CorsProperties(
                " http://localhost:5173, ,https://desktop.example.com,http://localhost:5173 ");

        assertEquals(List.of("http://localhost:5173", "https://desktop.example.com"),
                properties.parsedAllowedOrigins());
    }

    @Test
    void rejectsEmptyAllowlist() {
        assertThrows(IllegalStateException.class,
                () -> new CorsProperties(" , ").parsedAllowedOrigins());
    }

    @Test
    void rejectsWildcardAndNullOrigins() {
        assertThrows(IllegalStateException.class,
                () -> new CorsProperties("*").parsedAllowedOrigins());
        assertThrows(IllegalStateException.class,
                () -> new CorsProperties("null").parsedAllowedOrigins());
    }

    @Test
    void allowsPutForDraftReplacementEndpoints() {
        SecurityConfig securityConfig = new SecurityConfig();
        CorsProperties properties = new CorsProperties("http://localhost:5173");
        MockHttpServletRequest request = new MockHttpServletRequest("OPTIONS", "/api/sales/test-id");

        CorsConfiguration configuration = securityConfig.corsConfigurationSource(properties)
                .getCorsConfiguration(request);

        assertEquals(List.of("GET", "POST", "PUT", "PATCH", "OPTIONS"),
                configuration.getAllowedMethods());
    }
}
