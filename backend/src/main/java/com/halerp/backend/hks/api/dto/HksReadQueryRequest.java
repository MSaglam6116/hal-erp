package com.halerp.backend.hks.api.dto;

import java.util.Map;

public record HksReadQueryRequest(Map<String, String> criteria) {
    public HksReadQueryRequest { criteria = criteria == null ? Map.of() : Map.copyOf(criteria); }
    @Override public String toString() { return "HksReadQueryRequest[criteria=REDACTED]"; }
}
