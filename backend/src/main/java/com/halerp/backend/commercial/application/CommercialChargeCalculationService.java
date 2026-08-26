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
        if (definition.getEffect() == null || definition.getTransactionType() == null
                || definition.getBaseType() == null) {
            throw new InvalidCommercialChargeConfigurationException(
                    "Legacy commercial definitions without applicability cannot be calculated");
        }
        BigDecimal normalizedBase = money(baseAmount);
        BigDecimal rawAmount = switch (definition.getCalculationType()) {
            case PERCENTAGE -> normalizedBase.multiply(definition.getRate()).divide(ONE_HUNDRED);
            case FIXED -> definition.getFixedAmount();
        };
        BigDecimal amount = money(rawAmount);
        BigDecimal signedAmount = definition.getEffect() == CommercialEffect.ADD ? amount : amount.negate();
        return new CommercialChargeCalculation(definition.getRate(), definition.getFixedAmount(),
                normalizedBase, amount, signedAmount);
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

    public static BigDecimal signedMoney(BigDecimal amount) {
        if (amount == null) {
            throw new InvalidCommercialChargeConfigurationException("Commercial amount is required");
        }
        BigDecimal normalized = amount.setScale(2, RoundingMode.HALF_UP);
        if (normalized.precision() - normalized.scale() > 17) {
            throw new InvalidCommercialChargeConfigurationException("Commercial amount exceeds supported precision");
        }
        return normalized;
    }
}
