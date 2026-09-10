package com.halerp.backend.subscription.api.dto;

import com.halerp.backend.subscription.domain.*;

import java.math.BigDecimal;
import java.time.*;
import java.util.UUID;

public record SubscriptionOrderResponse(
        UUID id, String orderReference, SubscriptionOrderStatus status,
        UUID organizationId, String organizationCode, String organizationName,
        UUID productId, String productSku, String productName,
        int durationValue, SubscriptionDurationUnit durationUnit,
        UUID priceId, BigDecimal netAmount, BigDecimal vatRate, BigDecimal vatAmount,
        BigDecimal grossAmount, String currency,
        String accountHolderName, String bankName, String iban, String accountDetails,
        String instructionText, String tenantNote,
        LocalDate transferDate, String senderAccountName, String paymentNote,
        boolean receiptAvailable, String receiptOriginalName,
        Instant createdAt, Instant submittedAt, Instant reviewedAt,
        String rejectionReason, Instant cancelledAt
) {
    public static SubscriptionOrderResponse from(SubscriptionOrder order) {
        var organization = order.getOrganization();
        return new SubscriptionOrderResponse(order.getId(), order.getOrderReference(), order.getStatus(),
                organization.getId(), organization.getCode(), organization.getName(), order.getProductId(),
                order.getProductSkuSnapshot(), order.getProductNameSnapshot(), order.getDurationValueSnapshot(),
                order.getDurationUnitSnapshot(), order.getPriceId(), order.getNetAmountSnapshot(),
                order.getVatRateSnapshot(), order.getVatAmountSnapshot(), order.getGrossAmountSnapshot(),
                order.getCurrencySnapshot(), order.getPaymentAccountHolderSnapshot(), order.getPaymentBankNameSnapshot(),
                order.getPaymentIbanSnapshot(), order.getPaymentAccountDetailsSnapshot(),
                order.getPaymentInstructionSnapshot(), order.getTenantNote(), order.getTransferDate(),
                order.getSenderAccountName(), order.getPaymentNote(), order.getReceiptStorageKey() != null,
                order.getReceiptOriginalName(), order.getCreatedAt(), order.getSubmittedAt(), order.getReviewedAt(),
                order.getRejectionReason(), order.getCancelledAt());
    }
}
