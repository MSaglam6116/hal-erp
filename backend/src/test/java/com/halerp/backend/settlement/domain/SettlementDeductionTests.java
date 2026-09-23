package com.halerp.backend.settlement.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class SettlementDeductionTests {
    private final ProducerConsignmentSettlement settlement = mock(ProducerConsignmentSettlement.class);

    @Test void rejectsANonPositiveAmount() {
        assertThatThrownBy(() -> new SettlementDeduction(settlement, SettlementDeductionCategory.OTHER, "x", BigDecimal.ZERO))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new SettlementDeduction(settlement, SettlementDeductionCategory.OTHER, "x", new BigDecimal("-1")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test void rejectsABlankDescription() {
        assertThatThrownBy(() -> new SettlementDeduction(settlement, SettlementDeductionCategory.OTHER, " ", BigDecimal.TEN))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test void acceptsAValidDeduction() {
        SettlementDeduction deduction = new SettlementDeduction(settlement, SettlementDeductionCategory.CONTRACTUAL_EXPENSE,
                "Transport", new BigDecimal("25.00"));
        assertThat(deduction.getCategory()).isEqualTo(SettlementDeductionCategory.CONTRACTUAL_EXPENSE);
        assertThat(deduction.getAmount()).isEqualByComparingTo("25.00");
    }
}
