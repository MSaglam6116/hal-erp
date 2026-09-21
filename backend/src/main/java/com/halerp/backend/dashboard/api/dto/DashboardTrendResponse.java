package com.halerp.backend.dashboard.api.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Daily series behind the home page charts. A series is null (not zero) when the caller's role may not see it,
 * so the client can tell "no permission" from "no activity".
 */
public record DashboardTrendResponse(LocalDate from, LocalDate to, int days, List<Point> points, List<TopProduct> topProducts) {
    public record Point(LocalDate date, BigDecimal saleTotal, BigDecimal receiptTotal, BigDecimal collections, BigDecimal payments) {}
    public record TopProduct(UUID productId, String name, BigDecimal total) {}
}
