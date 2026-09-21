package com.halerp.backend.hks.api.dto;

import java.util.UUID;

public record ResolveInboundShipmentRequest(UUID producerId, UUID workplaceMappingId) {}
