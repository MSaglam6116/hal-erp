package com.halerp.backend.hks.api.dto;

import java.time.Instant;
import java.util.UUID;

public record HksReferenceEntryResponse(UUID id, String dataset, String externalId, String parentExternalId,
                                        String code, String displayName, boolean currentlyObserved,
                                        Instant firstSeenAt, Instant lastSeenAt) {}
