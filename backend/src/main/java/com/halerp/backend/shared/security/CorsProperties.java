package com.halerp.backend.shared.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.Arrays;
import java.util.List;

@ConfigurationProperties("halerp.web.cors")
public record CorsProperties(String allowedOrigins) {

    public List<String> parsedAllowedOrigins() {
        List<String> origins = Arrays.stream(allowedOrigins == null ? new String[0] : allowedOrigins.split(","))
                .map(String::trim)
                .filter(origin -> !origin.isBlank())
                .distinct()
                .toList();
        if (origins.isEmpty()) {
            throw new IllegalStateException("At least one CORS allowed origin must be configured");
        }
        if (origins.stream().anyMatch(origin -> origin.equals("*") || origin.equalsIgnoreCase("null"))) {
            throw new IllegalStateException("Wildcard and null CORS origins are not permitted");
        }
        return origins;
    }
}
