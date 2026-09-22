package com.halerp.backend.inventory.application;

import com.halerp.backend.inventory.api.dto.InventoryOperationSummaryResponse;
import com.halerp.backend.inventory.persistence.InventoryMovementRepository;
import com.halerp.backend.organization.application.BranchNotFoundException;
import com.halerp.backend.organization.persistence.BranchRepository;
import com.halerp.backend.shared.domain.UnitOfMeasure;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.*;
import java.util.Locale;
import java.util.UUID;

@Service
public class InventoryOperationSummaryService {
    static final ZoneId BUSINESS_ZONE = ZoneId.of("Europe/Istanbul");
    static final Instant UNBOUNDED_FROM = Instant.parse("0001-01-01T00:00:00Z");
    static final Instant UNBOUNDED_TO = Instant.parse("9999-12-31T23:59:59Z");
    static final UUID ALL_PRODUCTS = new UUID(0L, 0L);

    private final InventoryMovementRepository movementRepository;
    private final BranchRepository branchRepository;

    public InventoryOperationSummaryService(InventoryMovementRepository movementRepository,
                                            BranchRepository branchRepository) {
        this.movementRepository = movementRepository;
        this.branchRepository = branchRepository;
    }

    @Transactional(readOnly = true)
    public Page<InventoryOperationSummaryResponse> summarize(UUID branchId, LocalDate from, LocalDate to,
                                                              UUID productId, String search, int page, int size) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new InvalidInventoryMovementFilterException("Başlangıç tarihi bitiş tarihinden sonra olamaz.");
        }
        if (!branchRepository.existsById(branchId)) throw new BranchNotFoundException(branchId);
        Instant fromTime = from == null ? UNBOUNDED_FROM : from.atStartOfDay(BUSINESS_ZONE).toInstant();
        Instant toTime = to == null ? UNBOUNDED_TO : to.plusDays(1).atStartOfDay(BUSINESS_ZONE).toInstant();
        String normalizedSearch = search == null || search.isBlank()
                ? "" : search.trim().toUpperCase(Locale.forLanguageTag("tr-TR"));
        return movementRepository.operationSummary(branchId, productId == null ? ALL_PRODUCTS : productId,
                        normalizedSearch, fromTime, toTime,
                        PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100)))
                .map(row -> new InventoryOperationSummaryResponse(row.getProductId(), row.getProductCode(),
                        row.getProductName(), UnitOfMeasure.valueOf(row.getUnit()), row.getOpeningStock(),
                        row.getReceived(), row.getGoodsReceiptReversed(),
                        row.getConsignmentReceived(), row.getConsignmentReceiptReversed(),
                        row.getSold(), row.getSaleReturned(),
                        row.getAdjustmentIn(), row.getAdjustmentOut(), row.getWaste(), row.getAdjustmentInReversed(),
                        row.getAdjustmentOutReversed(), row.getWasteReversed(), row.getTransferIn(),
                        row.getTransferOut(), row.getTransferInReversed(), row.getTransferOutReversed(),
                        row.getOpeningInventory(), row.getOpeningInventoryReversed(),
                        row.getPeriodNetMovement(), row.getClosingStock(), row.getCurrentStock()));
    }
}
