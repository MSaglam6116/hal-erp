package com.halerp.backend.report.application;

import org.junit.jupiter.api.Test;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static org.assertj.core.api.Assertions.assertThat;

class ReportValueLabelsTests {
    @Test void businessEnumsAreLocalizedOnlyAtTheExportBoundary() {
        Map<String,Object> row = new LinkedHashMap<>(Map.of("status","COMPLETED","paymentMethod","CASH","configuredStatus","NORMAL","effectiveStatus","BLOCKED"));
        String csv = new String(SafeCsvWriter.write(List.of("Durum","Yöntem","Tanımlı","Etkin"),
                List.of("status","paymentMethod","configuredStatus","effectiveStatus"),List.of(row)),StandardCharsets.UTF_8);
        assertThat(csv).contains("\"Tamamlandı\";\"Nakit\";\"Normal\";\"Satış Bloklu\"")
                .doesNotContain("COMPLETED", "CASH", "NORMAL", "BLOCKED");
        assertThat(row).containsEntry("status","COMPLETED").containsEntry("paymentMethod","CASH");
    }
    @Test void alternateValuesAndUnknownValuesHaveDeterministicBusinessLabels() {
        assertThat(ReportValueLabels.format("status","DRAFT")).isEqualTo("Taslak");
        assertThat(ReportValueLabels.format("status","CANCELLED")).isEqualTo("İptal");
        assertThat(ReportValueLabels.format("status","REVERSED")).isEqualTo("Tersine Alındı");
        assertThat(ReportValueLabels.format("paymentMethod","BANK_TRANSFER")).isEqualTo("Banka Havalesi");
        assertThat(ReportValueLabels.format("paymentMethod","CREDIT_CARD")).isEqualTo("Kredi Kartı");
        assertThat(ReportValueLabels.format("paymentMethod","OTHER")).isEqualTo("Diğer");
        assertThat(ReportValueLabels.format("effectiveStatus","WARNING")).isEqualTo("Uyarı");
        assertThat(ReportValueLabels.format("status","FUTURE")).isEqualTo("Bilinmeyen değer");
        assertThat(ReportValueLabels.format("status",null)).isEmpty();
        assertThat(ReportValueLabels.format("customerName","CASH")).isEqualTo("CASH");
    }
    @Test void calendarDatesTimestampsDecimalsAndCsvSafetyRemainUnchanged() {
        String date="2026-10-04", timestamp="2026-10-03T21:30:00Z";
        String csv=new String(SafeCsvWriter.write(List.of("Tarih","Zaman","Tutar","Not"),List.of("saleDate","createdAt","totalAmount","note"),
                List.of(Map.of("saleDate",date,"createdAt",timestamp,"totalAmount",new java.math.BigDecimal("12.50"),"note","=synthetic"))),StandardCharsets.UTF_8);
        assertThat(csv).contains("\""+date+"\"", "\""+timestamp+"\"", "\"12.50\"", "\"'=synthetic\"");
    }
}
