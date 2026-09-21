package com.halerp.backend.hks.api.dto;

import com.halerp.backend.hks.domain.InboundReceiptType;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public record ConvertInboundShipmentRequest(@NotNull InboundReceiptType receiptType,
                                            @NotNull LocalDate receiptDate) {}
