package com.halerp.backend.hks.domain;

/**
 * A verified classification of an HKS bildirim type (a {@code hks_reference_entries} row in dataset
 * {@code BILDIRIM_TURLERI}) for hal rüsumu purposes, per 5957 sayılı Kanun m.4 and m.8, and Sebze ve
 * Meyve Ticareti ve Toptancı Halleri Hakkında Yönetmelik m.44(2)-(3). {@code TAXABLE} means the
 * bildirim type carries no statutory exemption and the fee must be calculated; every other value
 * names the specific statutory exemption category.
 *
 * <p>HAL ERP never guesses this mapping from an external bildirim-type identifier: the identifiers
 * HKS actually assigns to each bildirim type are official, remote-system codes this codebase has not
 * independently verified, so a {@link HksKunyeAllocation}'s bildirim type is only ever classified once
 * an operator with visibility into their own HKS account's reference data explicitly records the
 * mapping via {@link HksRusumNotificationTypeClassification}. Until that mapping exists, calculation
 * fails closed to {@link HksRusumOutcome#NEEDS_REVIEW}.</p>
 */
public enum HksRusumTransactionClassification {
    TAXABLE,
    EXEMPT_INDUSTRIAL_USE,
    EXEMPT_EXPORT,
    EXEMPT_ORGANIC_CERTIFIED,
    EXEMPT_GAP_CERTIFIED,
    EXEMPT_PRODUCER_DIRECT_RETAIL,
    EXEMPT_PRODUCER_ORGANIZATION_SALE
}
