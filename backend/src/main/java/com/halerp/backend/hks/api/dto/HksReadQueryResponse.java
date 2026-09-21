package com.halerp.backend.hks.api.dto;

import com.halerp.backend.hks.application.HksReadQueryType;

import java.util.List;

public record HksReadQueryResponse(HksReadQueryType queryType, boolean readOnly, boolean truncated,
                                   List<String> remoteErrorCodes, List<HksQueryRowResponse> rows) {
    public HksReadQueryResponse {
        remoteErrorCodes = remoteErrorCodes == null ? List.of() : List.copyOf(remoteErrorCodes);
        rows = rows == null ? List.of() : List.copyOf(rows);
    }
}
