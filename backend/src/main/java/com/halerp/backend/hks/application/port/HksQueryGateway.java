package com.halerp.backend.hks.application.port;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/** HAL-owned business query port. Phase 1 intentionally provides no implementation or runtime bean. */
public interface HksQueryGateway {
    QueryResult query(QueryRequest request);

    record QueryRequest(UUID accountId, String queryType, Map<String, String> criteria) {
        public QueryRequest { criteria = criteria == null ? Map.of() : Map.copyOf(criteria); }
    }
    record QueryRow(String externalIdentity, Map<String, String> values) {
        public QueryRow { values = values == null ? Map.of() : Map.copyOf(values); }
    }
    record QueryResult(List<QueryRow> rows, String continuationToken) {
        public QueryResult { rows = rows == null ? List.of() : List.copyOf(rows); }
    }
}
