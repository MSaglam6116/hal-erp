package com.halerp.backend.hks.application.port;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/** HAL-owned reference port; completeness must survive the integration boundary. */
public interface HksReferenceGateway {
    ReferenceResult fetch(ReferenceQuery query);

    record ReferenceResult(List<ReferenceEntry> entries, boolean truncated) {
        public ReferenceResult { entries = List.copyOf(entries); }
    }

    record ReferenceQuery(UUID accountId, String dataset, Map<String, String> criteria) {
        public ReferenceQuery { criteria = criteria == null ? Map.of() : Map.copyOf(criteria); }
    }
    record ReferenceEntry(String externalId, String code, String displayName,
                          Map<String, String> attributes) {
        public ReferenceEntry { attributes = attributes == null ? Map.of() : Map.copyOf(attributes); }
    }
}
