package com.halerp.backend.businessnumber.persistence;

import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import java.util.*;

/** Read-side source labels. One bounded query per page, never a request/query per movement. */
@Repository
public class BusinessReferenceRepository {
    private static final int BATCH_SIZE = 100;
    private final NamedParameterJdbcTemplate jdbc;
    public BusinessReferenceRepository(NamedParameterJdbcTemplate jdbc) { this.jdbc = jdbc; }

    public Map<Key, String> find(UUID organizationId, Collection<UUID> ids) {
        if (ids.isEmpty()) return Map.of();
        Map<Key, String> result = new HashMap<>();
        List<UUID> uniqueIds = new ArrayList<>(new LinkedHashSet<>(ids));
        // Also bound the legacy unpaged movement endpoint: one query per batch, not per row.
        for (int start = 0; start < uniqueIds.size(); start += BATCH_SIZE) {
        jdbc.query("""
                select id, 'SALE' as type, sale_number as number from sales where organization_id=:org and id in (:ids)
                union all select id, 'GOODS_RECEIPT', receipt_number from goods_receipts where organization_id=:org and id in (:ids)
                union all select id, 'CUSTOMER_COLLECTION', business_number from customer_collections where organization_id=:org and id in (:ids)
                union all select id, 'PRODUCER_PAYMENT', business_number from producer_payments where organization_id=:org and id in (:ids)
                union all select id, 'TREASURY_TRANSFER', reference_number from treasury_transfers where organization_id=:org and id in (:ids)
                """, Map.of("org", organizationId, "ids", uniqueIds.subList(start, Math.min(start + BATCH_SIZE, uniqueIds.size()))), row -> {
            result.put(new Key(row.getString("type"), row.getObject("id", UUID.class)), row.getString("number"));
        });
        }
        return result;
    }
    public record Key(String type, UUID id) {}
}
