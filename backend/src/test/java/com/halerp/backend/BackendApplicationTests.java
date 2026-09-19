package com.halerp.backend;

import com.halerp.backend.financial.persistence.FinancialMovementRepository;
import com.halerp.backend.financial.domain.FinancialMovementType;
import com.halerp.backend.sale.persistence.SaleRepository;
import com.halerp.backend.receiving.persistence.GoodsReceiptRepository;
import com.halerp.backend.inventory.persistence.InventoryMovementRepository;
import com.halerp.backend.inventory.persistence.StockTransferRepository;
import com.halerp.backend.audit.persistence.AuditEventRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;

import java.time.LocalDate;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class BackendApplicationTests {

    @Autowired FinancialMovementRepository movements;
    @Autowired SaleRepository sales;
    @Autowired GoodsReceiptRepository receipts;
    @Autowired InventoryMovementRepository inventoryMovements;
    @Autowired StockTransferRepository stockTransfers;
    @Autowired AuditEventRepository auditEvents;

    @Test
    void contextLoads() {
    }

    @Test
    void datedFinancialStatementQueriesExecuteAgainstPostgresql() {
        UUID missingAccount = UUID.randomUUID();
        LocalDate date = LocalDate.of(2026, 8, 29);

        assertThat(movements.calculateOpeningBalance(missingAccount, date)).isEqualByComparingTo("0");
        assertThat(movements.calculateStatementMovementTotal(missingAccount, date, date, null))
                .isEqualByComparingTo("0");
        assertThat(movements.findStatementMovements(missingAccount, date, date, null,
                PageRequest.of(0, 25))).isEmpty();
    }

    @Test
    void datedOperationalReportQueriesExecuteAgainstPostgresql() {
        UUID missingScope = UUID.randomUUID();
        LocalDate date = LocalDate.of(2026, 8, 29);

        assertThat(sales.summarizeCompleted(missingScope, missingScope, date, date).getTransactionCount()).isZero();
        assertThat(receipts.summarizeCompleted(missingScope, missingScope, date, date).getTransactionCount()).isZero();
        assertThat(movements.summarizeMovementType(missingScope,
                FinancialMovementType.CUSTOMER_COLLECTION, date, date)).isEqualByComparingTo("0");
    }

    @Test
    void inventoryMovementPaginationQueryAcceptsOptionalTimeBoundsOnPostgresql() {
        UUID missingBranch = UUID.randomUUID();

        assertThat(inventoryMovements.searchHistory(missingBranch, null, null, null, null,
                null, null,"", PageRequest.of(0, 1))).isEmpty();
        assertThat(inventoryMovements.searchHistory(missingBranch, null, null, null, null,
                Instant.parse("2026-08-29T00:00:00Z"), Instant.parse("2026-08-29T23:59:59Z"),"",
                PageRequest.of(0, 1))).isEmpty();
    }

    @Test
    void inventoryOperationSummaryGroupedPaginationExecutesAgainstPostgresql() {
        UUID missingBranch = UUID.randomUUID();
        assertThat(inventoryMovements.operationSummary(missingBranch, new UUID(0L, 0L), "",
                Instant.parse("0001-01-01T00:00:00Z"), Instant.parse("9999-12-31T23:59:59Z"),
                PageRequest.of(0, 25))).isEmpty();
        assertThat(inventoryMovements.operationSummary(missingBranch, new UUID(0L, 0L), "DOMATES",
                Instant.parse("2026-08-28T21:00:00Z"), Instant.parse("2026-08-29T21:00:00Z"),
                PageRequest.of(0, 25))).isEmpty();
    }

    @Test
    void stockTransferPaginationQueryAcceptsOptionalDatesOnPostgresql() {
        UUID missingScope = UUID.randomUUID();

        assertThat(stockTransfers.search(missingScope, missingScope, null, null, null, "",
                PageRequest.of(0, 1))).isEmpty();
        assertThat(stockTransfers.search(missingScope, missingScope, null,
                LocalDate.of(2026, 8, 29), LocalDate.of(2026, 8, 29), "",
                PageRequest.of(0, 1))).isEmpty();
    }

    @Test
    void auditPaginationQueryAcceptsOptionalFiltersOnPostgresql() {
        UUID missingOrganization = UUID.randomUUID();

        assertThat(auditEvents.search(missingOrganization, true, true, List.of(missingOrganization),
                List.of(com.halerp.backend.audit.domain.AuditEntityType.COMPANY),
                null, null, null, "", null, null, null, null, PageRequest.of(0, 100))).isEmpty();
    }

}
