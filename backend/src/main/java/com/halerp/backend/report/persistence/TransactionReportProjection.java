package com.halerp.backend.report.persistence;
import java.math.BigDecimal;
public interface TransactionReportProjection {
    long getTransactionCount(); BigDecimal getSubtotal(); BigDecimal getChargeTotal(); BigDecimal getTotalAmount();
}
