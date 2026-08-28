package com.halerp.backend.inventory.persistence;

import java.util.UUID;

public interface StockTransferItemCountProjection {
    UUID getTransferId();
    long getItemCount();
}
