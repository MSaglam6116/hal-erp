package com.halerp.backend.onboarding.application;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import java.math.BigDecimal;
import static org.assertj.core.api.Assertions.*;

class OpeningUnitCostTests {
    @ParameterizedTest @ValueSource(strings={"1.2345","1.2300","0.0001","0","12.34","1,2345","999999999999999.9999","1.23450"})
    void preservesEverySupportedValue(String raw){
        var cost=ImportRowValidator.unitCost(raw);
        assertThat(cost.scale()).isEqualTo(4);assertThat(cost).isEqualByComparingTo(new BigDecimal(raw.replace(',','.')));
    }
    @ParameterizedTest @ValueSource(strings={"1.23456","-0.0001","-0.00001","-1","invalid","1.234,5","1000000000000000","NaN"})
    void rejectsUnrepresentableOrInvalidCostsWithoutRounding(String raw){
        assertThatThrownBy(()->ImportRowValidator.unitCost(raw)).isInstanceOf(IllegalArgumentException.class);
    }
    @Test void genericCurrencyRoundingIsUnchanged(){
        assertThat(ImportRowValidator.money("1.2345",true)).isEqualByComparingTo("1.23");
    }
}
