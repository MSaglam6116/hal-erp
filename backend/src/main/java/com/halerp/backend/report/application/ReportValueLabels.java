package com.halerp.backend.report.application;

import java.util.Map;

/** Business-facing export labels; JSON/query values remain canonical. */
final class ReportValueLabels {
    private static final Map<String, String> STATUS = Map.of(
            "DRAFT", "Taslak", "COMPLETED", "Tamamlandı", "CANCELLED", "İptal", "REVERSED", "Tersine Alındı");
    private static final Map<String, String> PAYMENT = Map.of(
            "CASH", "Nakit", "BANK_TRANSFER", "Banka Havalesi", "CREDIT_CARD", "Kredi Kartı", "OTHER", "Diğer");
    private static final Map<String, String> RISK = Map.of(
            "NORMAL", "Normal", "WARNING", "Uyarı", "BLOCKED", "Satış Bloklu");

    private ReportValueLabels() {}

    static String format(String key, Object value) {
        if (value == null) return "";
        Map<String, String> labels = switch (key) {
            case "status" -> STATUS;
            case "paymentMethod" -> PAYMENT;
            case "configuredStatus", "effectiveStatus" -> RISK;
            default -> null;
        };
        return labels == null ? String.valueOf(value) : labels.getOrDefault(String.valueOf(value), "Bilinmeyen değer");
    }
}
