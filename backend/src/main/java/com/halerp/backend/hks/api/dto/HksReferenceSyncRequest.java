package com.halerp.backend.hks.api.dto;

import java.util.Map;

public record HksReferenceSyncRequest(Map<String, String> criteria) {
    public HksReferenceSyncRequest { criteria = criteria == null ? Map.of() : Map.copyOf(criteria); }
}
