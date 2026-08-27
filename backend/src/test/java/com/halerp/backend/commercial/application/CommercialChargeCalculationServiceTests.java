package com.halerp.backend.commercial.application;

import com.halerp.backend.commercial.domain.CommercialBaseType;
import com.halerp.backend.commercial.domain.CommercialCalculationType;
import com.halerp.backend.commercial.domain.CommercialChargeDefinition;
import com.halerp.backend.commercial.domain.CommercialChargeType;
import com.halerp.backend.commercial.domain.CommercialEffect;
import com.halerp.backend.commercial.domain.CommercialTransactionType;
import com.halerp.backend.organization.domain.Organization;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CommercialChargeCalculationServiceTests {

    private final CommercialChargeCalculationService service = new CommercialChargeCalculationService();

    @Test
    void percentageChargeRoundsEachSnapshotHalfUp() {
        CommercialChargeDefinition definition = percentageDefinition(CommercialEffect.ADD, "2.5000");

        CommercialChargeCalculation calculation = service.calculate(definition, new BigDecimal("10.21"));

        assertEquals(new BigDecimal("10.21"), calculation.baseAmount());
        assertEquals(new BigDecimal("0.26"), calculation.amount());
        assertEquals(new BigDecimal("0.26"), calculation.signedAmount());
    }

    @Test
    void deductChargeProducesNegativeSignedSnapshot() {
        CommercialChargeDefinition definition = percentageDefinition(CommercialEffect.DEDUCT, "10.0000");

        CommercialChargeCalculation calculation = service.calculate(definition, new BigDecimal("125.00"));

        assertEquals(new BigDecimal("12.50"), calculation.amount());
        assertEquals(new BigDecimal("-12.50"), calculation.signedAmount());
    }

    @Test
    void fixedChargeUsesConfiguredMoneyAmount() {
        CommercialChargeDefinition definition = new CommercialChargeDefinition(
                new Organization("Organization", "ORG"), "SERVICE", "Service fee",
                CommercialChargeType.SERVICE_FEE, CommercialCalculationType.FIXED,
                null, new BigDecimal("7.25"), CommercialTransactionType.SALE,
                CommercialEffect.ADD, CommercialBaseType.SALE_SUBTOTAL, true,
                LocalDate.of(2026, 1, 1), null);

        CommercialChargeCalculation calculation = service.calculate(definition, new BigDecimal("100.00"));

        assertEquals(new BigDecimal("7.25"), calculation.amount());
        assertEquals(new BigDecimal("7.25"), calculation.signedAmount());
    }

    @Test
    void inactiveDefinitionCannotBeCalculated() {
        CommercialChargeDefinition definition = percentageDefinition(CommercialEffect.ADD, "1.0000");
        definition.setActive(false);

        assertThrows(InactiveCommercialChargeException.class,
                () -> service.calculate(definition, new BigDecimal("100.00")));
    }

    @Test
    void negativeFinalMoneyIsRejected() {
        assertThrows(InvalidCommercialChargeConfigurationException.class,
                () -> CommercialChargeCalculationService.money(new BigDecimal("-0.01")));
    }

    @Test
    void signedMoneyPreservesNegativeChargeTotalsAndRoundsHalfUp() {
        assertEquals(new BigDecimal("-1.01"),
                CommercialChargeCalculationService.signedMoney(new BigDecimal("-1.005")));
    }

    private static CommercialChargeDefinition percentageDefinition(CommercialEffect effect, String rate) {
        return new CommercialChargeDefinition(
                new Organization("Organization", "ORG"), "COMMISSION", "Commission",
                CommercialChargeType.COMMISSION, CommercialCalculationType.PERCENTAGE,
                new BigDecimal(rate), null, CommercialTransactionType.SALE, effect,
                CommercialBaseType.SALE_SUBTOTAL, true, LocalDate.of(2026, 1, 1), null);
    }
}
