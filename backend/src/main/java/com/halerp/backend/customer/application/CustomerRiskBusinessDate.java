package com.halerp.backend.customer.application;

import org.springframework.stereotype.Component;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

/** One explicit calendar for risk projection, enforcement, reports and notifications. */
@Component
public class CustomerRiskBusinessDate {
    public static final ZoneId ZONE = ZoneId.of("Europe/Istanbul");
    private final Clock clock;

    public CustomerRiskBusinessDate(Clock clock) { this.clock = clock; }

    public LocalDate today() { return LocalDate.now(clock.withZone(ZONE)); }
}
