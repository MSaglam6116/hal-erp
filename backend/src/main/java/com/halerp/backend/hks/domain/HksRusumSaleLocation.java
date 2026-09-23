package com.halerp.backend.hks.domain;

/**
 * Whether a bildirim's underlying sale took place inside a registered toptancı hali or outside one,
 * per 5957 sayılı Kanun m.8/1 and Yönetmelik m.44/1 (1% in-hal, 2% outside). Determined from whether
 * the notification's {@code HksWorkplaceMapping} external workplace id is currently observed in the
 * {@code HAL_ICI_ISYERI} HKS reference dataset - never assumed from the selling branch alone.
 */
public enum HksRusumSaleLocation {
    IN_HALL,
    OUTSIDE_HALL
}
