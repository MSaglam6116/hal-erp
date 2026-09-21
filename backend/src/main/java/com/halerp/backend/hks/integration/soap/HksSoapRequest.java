package com.halerp.backend.hks.integration.soap;

import com.halerp.backend.hks.integration.contract.HksOperation;

import java.util.List;

public record HksSoapRequest(HksOperation operation, List<HksSoapElement> requestFields) {
    public HksSoapRequest {
        if (operation == null) throw new IllegalArgumentException("HKS operation is required");
        requestFields = requestFields == null ? List.of() : List.copyOf(requestFields);
    }
    @Override public String toString() { return "HksSoapRequest[operation=" + operation + ", fields=REDACTED]"; }
}
