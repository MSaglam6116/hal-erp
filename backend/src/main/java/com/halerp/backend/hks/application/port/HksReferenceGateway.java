package com.halerp.backend.hks.application.port;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/** HAL-owned read port. Phase 1 intentionally provides no implementation or runtime bean. */
public interface HksReferenceGateway {
    List<ReferenceEntry> fetch(ReferenceQuery query);

    record ReferenceQuery(UUID accountId, String dataset, Map<String, String> criteria) {
        public ReferenceQuery { criteria = criteria == null ? Map.of() : Map.copyOf(criteria); }
    }
    record ReferenceEntry(String externalId, String code, String displayName,
                          Map<String, String> attributes) {
        public ReferenceEntry { attributes = attributes == null ? Map.of() : Map.copyOf(attributes); }
    }
}
