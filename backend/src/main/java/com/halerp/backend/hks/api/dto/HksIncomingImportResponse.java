package com.halerp.backend.hks.api.dto;

import java.util.List;
import java.util.UUID;

public record HksIncomingImportResponse(int receivedCount, int newObservationCount, int replayCount,
        int changedObservationCount, boolean truncated, List<UUID> observationIds) {
    public HksIncomingImportResponse { observationIds = List.copyOf(observationIds); }
}
