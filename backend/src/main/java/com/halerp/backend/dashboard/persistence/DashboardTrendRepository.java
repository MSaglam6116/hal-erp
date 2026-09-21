package com.halerp.backend.dashboard.persistence;

import com.halerp.backend.dashboard.api.dto.DashboardTrendResponse.TopProduct;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.util.*;

/** One grouped query per series: the home page never loops over days or rows. */
@Repository
public class DashboardTrendRepository {
    private final NamedParameterJdbcTemplate jdbc;

    public DashboardTrendRepository(NamedParameterJdbcTemplate jdbc) { this.jdbc = jdbc; }

    public Map<LocalDate, BigDecimal> dailySales(UUID organizationId, UUID branchId, LocalDate from, LocalDate to) {
        return series("select sale_date as day, sum(total_amount) as value from sales where organization_id=:org and branch_id=:branch "
                + "and status='COMPLETED' and sale_date between :from and :to group by sale_date", organizationId, branchId, from, to);
    }

    public Map<LocalDate, BigDecimal> dailyReceipts(UUID organizationId, UUID branchId, LocalDate from, LocalDate to) {
        return series("select receipt_date as day, sum(producer_payable_amount) as value from goods_receipts where organization_id=:org and branch_id=:branch "
                + "and status='COMPLETED' and receipt_date between :from and :to group by receipt_date", organizationId, branchId, from, to);
    }

    /** Customer collections net of their reversals (ledger amounts are negative for collections). */
    public Map<LocalDate, BigDecimal> dailyCollections(UUID organizationId, LocalDate from, LocalDate to) {
        return ledger(organizationId, "CUSTOMER_COLLECTION", "CUSTOMER_COLLECTION_REVERSAL", from, to);
    }

    public Map<LocalDate, BigDecimal> dailyPayments(UUID organizationId, LocalDate from, LocalDate to) {
        return ledger(organizationId, "PRODUCER_PAYMENT", "PRODUCER_PAYMENT_REVERSAL", from, to);
    }

    public List<TopProduct> topProducts(UUID organizationId, UUID branchId, LocalDate from, LocalDate to, int limit) {
        return jdbc.query("select p.id as product_id, p.name as name, sum(i.line_total) as total from sale_items i "
                + "join sales s on s.id=i.sale_id join products p on p.id=i.product_id "
                + "where s.organization_id=:org and s.branch_id=:branch and s.status='COMPLETED' and s.sale_date between :from and :to "
                + "group by p.id, p.name order by total desc, p.name limit :limit",
                parameters(organizationId, branchId, from, to).addValue("limit", limit),
                (row, index) -> new TopProduct(row.getObject("product_id", UUID.class), row.getString("name"), row.getBigDecimal("total")));
    }

    private Map<LocalDate, BigDecimal> ledger(UUID organizationId, String movement, String reversal, LocalDate from, LocalDate to) {
        return series("select movement_date as day, -sum(amount) as value from financial_movements where organization_id=:org "
                + "and movement_type in ('" + movement + "','" + reversal + "') and movement_date between :from and :to group by movement_date",
                organizationId, null, from, to);
    }

    private Map<LocalDate, BigDecimal> series(String sql, UUID organizationId, UUID branchId, LocalDate from, LocalDate to) {
        Map<LocalDate, BigDecimal> result = new HashMap<>();
        jdbc.query(sql, parameters(organizationId, branchId, from, to), row -> {
            Date day = row.getDate("day");
            result.put(day.toLocalDate(), row.getBigDecimal("value"));
        });
        return result;
    }

    private static MapSqlParameterSource parameters(UUID organizationId, UUID branchId, LocalDate from, LocalDate to) {
        return new MapSqlParameterSource().addValue("org", organizationId).addValue("branch", branchId)
                .addValue("from", Date.valueOf(from)).addValue("to", Date.valueOf(to));
    }
}
