package com.halerp.backend.hks.domain;

/** HAL business source identity. These values are not HKS notification-type IDs. */
public enum HksNotificationSourceType {
    GOODS_RECEIPT,
    CONSIGNMENT_RECEIPT,
    INBOUND_SHIPMENT,
    /**
     * Phase 5D: {@code sourceId} is an {@code HksKunyeAllocation.id}. Traceability to the Sale,
     * SaleItem, HksKunye, HksAccount and the immutable {@code HksKunyeAllocationLotBinding}
     * physical evidence is reached entirely through that allocation's own existing foreign key
     * chain - no parallel sales-notification table is introduced.
     */
    SALE_KUNYE_ALLOCATION
}
