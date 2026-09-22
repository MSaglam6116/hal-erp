package com.halerp.backend.hks.application;

import com.halerp.backend.hks.integration.contract.HksOperation;

public enum HksReadQueryType {
    REGISTERED_PERSON(HksOperation.KAYITLI_KISI),
    REFERENCE_KUNYES(HksOperation.REFERANS_KUNYELER),
    OUTGOING_NOTIFICATIONS(HksOperation.BILDIRIMCININ_YAPTIGI),
    INCOMING_NOTIFICATIONS(HksOperation.BILDIRIMCIYE_YAPILAN),
    BULK_KUNYE(HksOperation.TOPLU_KUNYE),
    NOTIFICATION_LABEL(HksOperation.BILDIRIM_ETIKET),
    HAL_WORKPLACES(HksOperation.HAL_ICI_ISYERI),
    DEPOTS(HksOperation.DEPOLAR),
    BRANCHES(HksOperation.SUBELER);

    private final HksOperation operation;
    HksReadQueryType(HksOperation operation) { this.operation = operation; }
    public HksOperation operation() { return operation; }
}
