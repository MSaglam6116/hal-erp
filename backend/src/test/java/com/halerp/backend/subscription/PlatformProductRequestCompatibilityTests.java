package com.halerp.backend.subscription;

import com.halerp.backend.platform.api.dto.PlatformProductRequest;
import com.halerp.backend.subscription.domain.SubscriptionDurationUnit;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

class PlatformProductRequestCompatibilityTests {
    private final JsonMapper mapper = JsonMapper.builder().findAndAddModules().build();

    @Test
    void legacyDurationMonthsJsonRemainsMonthBasedWhileNewPayloadSupportsDays() throws Exception {
        PlatformProductRequest legacy = mapper.readValue("""
                {"sku":"LEGACY-12M","name":"Legacy","durationMonths":12,"sortOrder":10,"visible":true}
                """, PlatformProductRequest.class);
        PlatformProductRequest daily = mapper.readValue("""
                {"sku":"DEMO-14D","name":"Demo","durationValue":14,"durationUnit":"DAYS","sortOrder":20,"visible":true}
                """, PlatformProductRequest.class);

        assertThat(legacy.isDurationValid()).isTrue();
        assertThat(legacy.effectiveDurationValue()).isEqualTo(12);
        assertThat(legacy.effectiveDurationUnit()).isEqualTo(SubscriptionDurationUnit.MONTHS);
        assertThat(daily.isDurationValid()).isTrue();
        assertThat(daily.effectiveDurationValue()).isEqualTo(14);
        assertThat(daily.effectiveDurationUnit()).isEqualTo(SubscriptionDurationUnit.DAYS);
    }
}
