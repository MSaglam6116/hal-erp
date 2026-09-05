package com.halerp.backend.shared.security;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.DefaultCorsProcessor;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
    void allowsExistingMethodsAndDeleteForProductMedia() {
        SecurityConfig securityConfig = new SecurityConfig();
        CorsProperties properties = new CorsProperties("http://localhost:5173");
        MockHttpServletRequest request = new MockHttpServletRequest("OPTIONS", "/api/sales/test-id");

        CorsConfiguration configuration = securityConfig.corsConfigurationSource(properties)
                .getCorsConfiguration(request);

        assertEquals(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"),
                configuration.getAllowedMethods());
    }

    @Test
    void acceptsDeletePreflightOnlyForConfiguredOrigin() throws Exception {
        CorsConfiguration configuration = configuration("halerp://app");
        MockHttpServletRequest allowed = preflight("halerp://app", HttpMethod.DELETE);
        MockHttpServletResponse allowedResponse = new MockHttpServletResponse();

        assertTrue(new DefaultCorsProcessor().processRequest(configuration, allowed, allowedResponse));
        assertEquals("halerp://app", allowedResponse.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
        assertTrue(allowedResponse.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS).contains("DELETE"));

        MockHttpServletResponse rejectedResponse = new MockHttpServletResponse();
        assertFalse(new DefaultCorsProcessor().processRequest(configuration,
                preflight("https://untrusted.example", HttpMethod.DELETE), rejectedResponse));
        assertEquals(403, rejectedResponse.getStatus());
    }

    @Test
    void existingGetPostAndPatchPreflightsRemainAccepted() throws Exception {
        CorsConfiguration configuration = configuration("http://localhost:5173");
        for (HttpMethod method : List.of(HttpMethod.GET, HttpMethod.POST, HttpMethod.PATCH)) {
            assertTrue(new DefaultCorsProcessor().processRequest(configuration,
                    preflight("http://localhost:5173", method), new MockHttpServletResponse()));
        }
    }

    private static CorsConfiguration configuration(String origin) {
        return new SecurityConfig().corsConfigurationSource(new CorsProperties(origin))
                .getCorsConfiguration(new MockHttpServletRequest("OPTIONS", "/api/products/test/image"));
    }

    private static MockHttpServletRequest preflight(String origin, HttpMethod method) {
        MockHttpServletRequest request = new MockHttpServletRequest("OPTIONS", "/api/products/test/image");
        request.addHeader(HttpHeaders.ORIGIN, origin);
        request.addHeader(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, method.name());
        request.addHeader(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "Authorization, Content-Type");
        return request;
    }
}
