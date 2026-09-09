package com.halerp.backend.product.api.dto;

import java.util.List;
import java.util.UUID;

public record OfficialCatalogProductResponse(UUID id, String name, String source,
                                             List<Variant> variants) {
    public record Variant(UUID id, String name, String notificationUnit, UUID organizationProductId,
                          String organizationProductName, boolean active) {}
}
