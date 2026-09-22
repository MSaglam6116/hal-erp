package com.halerp.backend.hks.application.port;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** HAL-owned business query port. Phase 1 intentionally provides no implementation or runtime bean. */
public interface HksQueryGateway {
    QueryResult query(QueryRequest request);

    record QueryRequest(UUID organizationId, UUID accountId, String queryType, Map<String, String> criteria) {
        public QueryRequest { criteria = criteria == null ? Map.of() : Map.copyOf(criteria); }
        public QueryRequest(UUID accountId, String queryType, Map<String, String> criteria) {
            this(null, accountId, queryType, criteria);
        }
        @Override public String toString() { return "QueryRequest[organizationId=" + organizationId + ", accountId=" + accountId + ", queryType=" + queryType + ", criteria=REDACTED]"; }
    }
    enum ValuePresence { VALUE, NIL }
    record QueryValue(ValuePresence presence, String lexicalValue, BigDecimal decimalValue) {
        public QueryValue {
            if (presence == ValuePresence.VALUE && lexicalValue == null) {
                throw new IllegalArgumentException("A present HKS value requires its lexical representation");
            }
            if (presence == ValuePresence.NIL && (lexicalValue != null || decimalValue != null)) {
                throw new IllegalArgumentException("A nil HKS value cannot contain data");
            }
        }
        public static QueryValue text(String lexicalValue) {
            return new QueryValue(ValuePresence.VALUE, lexicalValue, null);
        }
        public static QueryValue decimal(String lexicalValue, BigDecimal value) {
            return new QueryValue(ValuePresence.VALUE, lexicalValue, value);
        }
        public static QueryValue nil() { return new QueryValue(ValuePresence.NIL, null, null); }
    }
    record QueryRow(String externalIdentity, Map<String, QueryValue> values) {
        public QueryRow { values = values == null ? Map.of() : Map.copyOf(values); }
        @Override public String toString() { return "QueryRow[REDACTED, fieldCount=" + values.size() + "]"; }
    }
    record QueryResult(List<QueryRow> rows, boolean truncated, List<String> remoteErrorCodes) {
        public QueryResult {
            rows = rows == null ? List.of() : List.copyOf(rows);
            remoteErrorCodes = remoteErrorCodes == null ? List.of() : List.copyOf(remoteErrorCodes);
        }
        @Override public String toString() { return "QueryResult[rowCount=" + rows.size() + ", truncated=" + truncated + "]"; }
    }
}
