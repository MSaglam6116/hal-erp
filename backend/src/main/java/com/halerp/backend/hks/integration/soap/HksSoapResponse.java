package com.halerp.backend.hks.integration.soap;

import com.halerp.backend.hks.application.port.HksQueryGateway;
import com.halerp.backend.hks.integration.contract.HksOperation;

import java.time.Duration;
import java.util.List;

public record HksSoapResponse(HksOperation operation,
                              List<String> envelopeErrorCodes,
                              String processCode,
                              String resultErrorCode,
                              String resultMessage,
                              List<HksQueryGateway.QueryRow> rows,
                              boolean resultCollectionPresent,
                              boolean truncated,
                              String sanitizedResponseSha256,
                              int responseSizeBytes,
                              Duration latency) {
    public HksSoapResponse {
        envelopeErrorCodes = envelopeErrorCodes == null ? List.of() : List.copyOf(envelopeErrorCodes);
        rows = rows == null ? List.of() : List.copyOf(rows);
    }
    @Override public String toString() {
        return "HksSoapResponse[operation=" + operation + ", rowCount=" + rows.size()
                + ", truncated=" + truncated + ", responseHash=" + sanitizedResponseSha256 + "]";
    }
}
