package com.halerp.backend.businessnumber.api;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import java.util.Set;

/** Number fields are absent from create/update contracts; reject attempts to smuggle them in as extra JSON. */
public interface ServerNumberedRequest {
    Set<String> SERVER_FIELDS = Set.of("businessNumber", "saleNumber", "receiptNumber", "transferNumber", "lotNumber", "referenceNumber");

    @JsonAnySetter
    default void unknownField(String name, Object ignoredValue) {
        // External referenceNumber on collection/payment DTOs is a recognized property, so never reaches here.
        if (SERVER_FIELDS.contains(name)) throw new IllegalArgumentException("İşlem numarası sunucu tarafından oluşturulur ve değiştirilemez.");
    }
}
