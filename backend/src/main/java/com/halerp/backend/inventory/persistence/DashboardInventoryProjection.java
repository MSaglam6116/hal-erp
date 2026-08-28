package com.halerp.backend.inventory.persistence;

public interface DashboardInventoryProjection {
    long getRowCount();
    long getPositiveRowCount();
    long getZeroRowCount();
}
