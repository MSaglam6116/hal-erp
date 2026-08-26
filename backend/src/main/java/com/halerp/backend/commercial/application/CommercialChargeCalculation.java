package com.halerp.backend.commercial.application;

import java.math.BigDecimal;

public record CommercialChargeCalculation(
        BigDecimal rate,
        BigDecimal fixedAmount,
        BigDecimal baseAmount,
        BigDecimal amount,
        BigDecimal signedAmount
) {}
