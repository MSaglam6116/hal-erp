package com.halerp.backend.commercial.application;

import com.halerp.backend.commercial.domain.*;
import org.springframework.stereotype.Component;
import java.math.*;

@Component
public class CommercialChargeCalculationService {
    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");

    public CommercialChargeCalculation calculate(CommercialChargeDefinition definition, BigDecimal baseAmount) {
        if (!definition.isActive()) {
            throw new InactiveCommercialChargeException(definition.getId());
        }
        BigDecimal normalizedBase = money(baseAmount);
        BigDecimal rawAmount = switch (definition.getCalculationType()) {
            case PERCENTAGE -> normalizedBase.multiply(definition.getRate()).divide(ONE_HUNDRED);
            case FIXED -> definition.getFixedAmount();
        };
        return new CommercialChargeCalculation(definition.getRate(), definition.getFixedAmount(),
                normalizedBase, money(rawAmount));
    }

    public static BigDecimal money(BigDecimal amount) {
        if (amount == null || amount.signum() < 0) {
            throw new InvalidCommercialChargeConfigurationException("Commercial amount must be non-negative");
        }
        BigDecimal normalized = amount.setScale(2, RoundingMode.HALF_UP);
        if (normalized.precision() - normalized.scale() > 17) {
            throw new InvalidCommercialChargeConfigurationException("Commercial amount exceeds supported precision");
        }
        return normalized;
    }
}
