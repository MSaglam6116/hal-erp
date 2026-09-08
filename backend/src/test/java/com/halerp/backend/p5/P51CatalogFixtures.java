package com.halerp.backend.p5;

import com.halerp.backend.platform.application.PlatformCatalogService;
import com.halerp.backend.platform.api.dto.*;
import com.halerp.backend.platform.domain.PlatformProductStatus;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

final class P51CatalogFixtures {
    static PlatformProductResponse create(PlatformCatalogService catalog) {
        var product = catalog.create(new PlatformProductRequest("TEST-" + UUID.randomUUID(), "Test ERP",
                null, null, 1, 10, true, null));
        catalog.addPrice(product.id(), new PlatformPriceRequest(new BigDecimal("100"), new BigDecimal("20"), "TRY",
                LocalDate.now(PlatformCatalogService.BUSINESS_ZONE), null));
        return catalog.changeStatus(product.id(), PlatformProductStatus.ACTIVE);
    }
}
