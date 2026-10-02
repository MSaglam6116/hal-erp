package com.halerp.backend.report.application;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Preserves SQL calendar dates at the generic report boundary, without changing timestamp or numeric values. */
final class ReportRowValues {
    private ReportRowValues() {}

    static List<Map<String, Object>> normalize(List<Map<String, Object>> rows) {
        return rows.stream().map(ReportRowValues::normalize).toList();
    }

    static Map<String, Object> normalize(Map<String, Object> row) {
        Map<String, Object> result = new LinkedHashMap<>();
        row.forEach((key, value) -> result.put(key,
                value instanceof java.sql.Date date ? date.toLocalDate().toString()
                        : value instanceof LocalDate date ? date.toString() : value));
        return result;
    }
}
