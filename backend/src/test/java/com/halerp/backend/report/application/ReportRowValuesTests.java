package com.halerp.backend.report.application;

import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import static org.assertj.core.api.Assertions.*;

class ReportRowValuesTests {
    @Test void sqlAndJavaCalendarDatesBecomeIsoDatesWithoutMutatingTheInput() {
        Map<String,Object> row=new LinkedHashMap<>();
        row.put("arbitraryAlias",java.sql.Date.valueOf("2026-10-01"));
        row.put("localDate",LocalDate.of(2026,1,1));row.put("optional",null);
        var result=ReportRowValues.normalize(List.of(row)).getFirst();
        assertThat(result).containsEntry("arbitraryAlias","2026-10-01")
                .containsEntry("localDate","2026-01-01").containsEntry("optional",null);
        assertThat(row.get("arbitraryAlias")).isInstanceOf(java.sql.Date.class);
        assertThat(result.keySet()).containsExactlyElementsOf(row.keySet());
    }

    @Test void timestampInstantOffsetAndNonTemporalValuesRetainTheirTypesAndValues() {
        Map<String,Object> row=new LinkedHashMap<>();
        row.put("timestamp",java.sql.Timestamp.from(Instant.parse("2026-09-30T21:42:37.123456Z")));
        row.put("localTimestamp",LocalDateTime.of(2026,10,1,0,42,37));
        row.put("offsetTimestamp",OffsetDateTime.parse("2026-10-01T00:42:37+03:00"));
        row.put("instant",Instant.parse("2026-09-30T21:42:37Z"));
        row.put("legacyInstant",new java.util.Date(1_234_567));
        row.put("amount",new BigDecimal("123.4500"));row.put("id",UUID.randomUUID());
        row.put("count",42L);row.put("complete",false);row.put("text","2026-10-01T00:42:37+03:00");
        var result=ReportRowValues.normalize(row);
        row.forEach((key,value)->assertThat(result.get(key)).isSameAs(value));
    }
}
