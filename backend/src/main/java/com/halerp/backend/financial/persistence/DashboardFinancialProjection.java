package com.halerp.backend.financial.persistence;

import java.math.BigDecimal;

public interface DashboardFinancialProjection {
    BigDecimal getPositiveBalanceTotal();
    long getPositiveBalanceCount();
}
