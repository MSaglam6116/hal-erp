package com.halerp.backend.platform.application;

import com.halerp.backend.platform.domain.PlatformProductPrice;
import com.halerp.backend.platform.persistence.PlatformProductPriceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.*;

@Service
public class EffectivePlatformPriceService {
    private final PlatformProductPriceRepository prices;
    private final Clock clock;

    public EffectivePlatformPriceService(PlatformProductPriceRepository prices, Clock clock) {
        this.prices = prices;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Map<UUID, PlatformProductPrice> current(Collection<UUID> productIds) {
        return effectiveOn(productIds, today());
    }

    @Transactional(readOnly = true)
    public Map<UUID, PlatformProductPrice> effectiveOn(Collection<UUID> productIds, LocalDate date) {
        Map<UUID, PlatformProductPrice> result = new HashMap<>();
        if (productIds.isEmpty()) return result;
        for (PlatformProductPrice price : prices.findEffective(productIds, date)) {
            if (result.putIfAbsent(price.getProductId(), price) != null) {
                throw new IllegalStateException("Bir paket için çakışan fiyatlar bulundu.");
            }
        }
        return result;
    }

    public LocalDate today() {
        return clock.instant().atZone(PlatformCatalogService.BUSINESS_ZONE).toLocalDate();
    }
}
