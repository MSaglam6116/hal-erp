package com.halerp.backend.receiving.application;

import com.halerp.backend.product.domain.Product;
import com.halerp.backend.shared.domain.UnitOfMeasure;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Shared physical validation only; accounting rules stay in their respective aggregates. */
public final class ReceivingItemValidator {
    private ReceivingItemValidator() {}

    public static void validate(List<? extends InboundReceiptItemData> items, Map<UUID, Product> products) {
        Set<ItemKey> keys = new HashSet<>();
        for (InboundReceiptItemData item : items) {
            if (!keys.add(new ItemKey(item.productId(), item.unit()))) {
                throw new DuplicateReceiptItemException(item.productId(), item.unit());
            }
            Product product = products.get(item.productId());
            if (product.getDefaultUnit() != item.unit()) {
                throw new ProductUnitMismatchException(product.getId(), product.getDefaultUnit(), item.unit());
            }
            validateWeights(item);
        }
    }

    private static void validateWeights(InboundReceiptItemData item) {
        if (item.grossWeightKg() == null || item.tareWeightKg() == null) return;
        if (item.tareWeightKg().compareTo(item.grossWeightKg()) > 0) {
            throw new InvalidWeightException("Tare weight must not exceed gross weight");
        }
        if (item.netWeightKg() != null
                && item.netWeightKg().compareTo(item.grossWeightKg().subtract(item.tareWeightKg())) != 0) {
            throw new InvalidWeightException("Net weight must equal gross weight minus tare weight");
        }
    }

    private record ItemKey(UUID productId, UnitOfMeasure unit) {}
}
