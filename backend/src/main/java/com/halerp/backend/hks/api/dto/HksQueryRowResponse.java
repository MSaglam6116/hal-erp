package com.halerp.backend.hks.api.dto;

import java.util.Map;

public record HksQueryRowResponse(String externalIdentity, Map<String, HksQueryValueResponse> values) {
    public HksQueryRowResponse { values = values == null ? Map.of() : Map.copyOf(values); }
    @Override public String toString() { return "HksQueryRowResponse[REDACTED, fieldCount=" + values.size() + "]"; }
}
