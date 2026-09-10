package com.halerp.backend.subscription.domain;

import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.platform.domain.*;
import com.halerp.backend.user.domain.AppUser;
import jakarta.persistence.*;

import java.math.*;
import java.time.*;
import java.util.*;

@Entity
@Table(name = "subscription_orders")
public class SubscriptionOrder {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "organization_id") private Organization organization;
    @Column(name = "product_id", nullable = false, updatable = false) private UUID productId;
    @Column(name = "price_id", nullable = false, updatable = false) private UUID priceId;
    @org.hibernate.annotations.Generated(event = org.hibernate.generator.EventType.INSERT, writable = true)
    @Column(name = "order_reference", nullable = false, updatable = false, length = 40) private String orderReference;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 30) private SubscriptionOrderStatus status;
    @Column(name = "product_sku_snapshot", nullable = false, updatable = false, length = 50) private String productSkuSnapshot;
    @Column(name = "product_name_snapshot", nullable = false, updatable = false, length = 150) private String productNameSnapshot;
    @Column(name = "duration_value_snapshot", nullable = false, updatable = false) private int durationValueSnapshot;
    @Enumerated(EnumType.STRING) @Column(name = "duration_unit_snapshot", nullable = false, updatable = false, length = 10) private SubscriptionDurationUnit durationUnitSnapshot;
    @Column(name = "net_amount_snapshot", nullable = false, updatable = false, precision = 19, scale = 2) private BigDecimal netAmountSnapshot;
    @Column(name = "vat_rate_snapshot", nullable = false, updatable = false, precision = 5, scale = 2) private BigDecimal vatRateSnapshot;
    @Column(name = "vat_amount_snapshot", nullable = false, updatable = false, precision = 19, scale = 2) private BigDecimal vatAmountSnapshot;
    @Column(name = "gross_amount_snapshot", nullable = false, updatable = false, precision = 19, scale = 2) private BigDecimal grossAmountSnapshot;
    @Column(name = "currency_snapshot", nullable = false, updatable = false, length = 3) private String currencySnapshot;
    @Column(name = "payment_account_holder_snapshot", nullable = false, updatable = false, length = 150) private String paymentAccountHolderSnapshot;
    @Column(name = "payment_bank_name_snapshot", nullable = false, updatable = false, length = 150) private String paymentBankNameSnapshot;
    @Column(name = "payment_iban_snapshot", nullable = false, updatable = false, length = 34) private String paymentIbanSnapshot;
    @Column(name = "payment_account_details_snapshot", updatable = false, length = 300) private String paymentAccountDetailsSnapshot;
    @Column(name = "payment_instruction_snapshot", nullable = false, updatable = false, length = 2000) private String paymentInstructionSnapshot;
    @Column(name = "tenant_note", updatable = false, length = 1000) private String tenantNote;
    @Column(name = "transfer_date") private LocalDate transferDate;
    @Column(name = "sender_account_name", length = 150) private String senderAccountName;
    @Column(name = "payment_note", length = 1000) private String paymentNote;
    @Column(name = "receipt_storage_key", length = 100) private String receiptStorageKey;
    @Column(name = "receipt_original_name", length = 255) private String receiptOriginalName;
    @Column(name = "receipt_content_type", length = 50) private String receiptContentType;
    @Column(name = "receipt_size_bytes") private Long receiptSizeBytes;
    @Column(name = "receipt_sha256", length = 64) private String receiptSha256;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "created_by_user_id", updatable = false) private AppUser createdBy;
    @Column(name = "submitted_at") private Instant submittedAt;
    @Column(name = "reviewed_at") private Instant reviewedAt;
    @Column(name = "reviewed_by") private UUID reviewedBy;
    @Column(name = "rejection_reason", length = 1000) private String rejectionReason;
    @Column(name = "approved_subscription_id") private UUID approvedSubscriptionId;
    @Column(name = "cancelled_at") private Instant cancelledAt;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Version @Column(nullable = false) private long version;

    protected SubscriptionOrder() {}

    public SubscriptionOrder(Organization organization, AppUser createdBy, PlatformProduct product,
                             PlatformProductPrice price, PlatformPaymentSettings paymentSettings,
                             String tenantNote, Instant now) {
        this.organization = Objects.requireNonNull(organization); this.createdBy = Objects.requireNonNull(createdBy);
        productId = Objects.requireNonNull(product.getId()); priceId = Objects.requireNonNull(price.getId());
        productSkuSnapshot = product.getSku(); productNameSnapshot = product.getName();
        durationValueSnapshot = product.getDurationValue(); durationUnitSnapshot = product.getDurationUnit();
        netAmountSnapshot = price.getNetAmount(); vatRateSnapshot = price.getVatRate();
        vatAmountSnapshot = netAmountSnapshot.multiply(vatRateSnapshot.movePointLeft(2)).setScale(2, RoundingMode.HALF_UP);
        grossAmountSnapshot = netAmountSnapshot.add(vatAmountSnapshot); currencySnapshot = price.getCurrency();
        paymentAccountHolderSnapshot = paymentSettings.getAccountHolderName(); paymentBankNameSnapshot = paymentSettings.getBankName();
        paymentIbanSnapshot = paymentSettings.getIban(); paymentAccountDetailsSnapshot = paymentSettings.getAccountDetails();
        paymentInstructionSnapshot = paymentSettings.getInstructionText(); this.tenantNote = text(tenantNote);
        status = SubscriptionOrderStatus.AWAITING_PAYMENT; createdAt = now; updatedAt = now;
    }

    public void reportPayment(LocalDate transferDate, String senderAccountName, String paymentNote,
                              Receipt receipt, Instant now) {
        if (status != SubscriptionOrderStatus.AWAITING_PAYMENT) throw new IllegalStateException("Yalnız ödeme bekleyen sipariş bildirilebilir.");
        this.transferDate = Objects.requireNonNull(transferDate); this.senderAccountName = text(senderAccountName);
        this.paymentNote = text(paymentNote);
        if (receipt != null) {
            receiptStorageKey = receipt.storageKey(); receiptOriginalName = receipt.originalName();
            receiptContentType = receipt.contentType(); receiptSizeBytes = receipt.size(); receiptSha256 = receipt.sha256();
        }
        status = SubscriptionOrderStatus.PAYMENT_REPORTED; submittedAt = now; updatedAt = now;
    }

    public boolean samePaymentReport(LocalDate date, String sender, String note) {
        return status == SubscriptionOrderStatus.PAYMENT_REPORTED && Objects.equals(transferDate, date)
                && Objects.equals(senderAccountName, text(sender)) && Objects.equals(paymentNote, text(note));
    }

    public void approve(UUID reviewer, UUID subscriptionId, Instant now) {
        if (status == SubscriptionOrderStatus.APPROVED) return;
        if (status != SubscriptionOrderStatus.PAYMENT_REPORTED) throw new IllegalStateException("Yalnız ödeme bildirilen sipariş onaylanabilir.");
        status = SubscriptionOrderStatus.APPROVED; reviewedBy = Objects.requireNonNull(reviewer);
        approvedSubscriptionId = Objects.requireNonNull(subscriptionId); reviewedAt = now; updatedAt = now;
    }

    public void reject(UUID reviewer, String reason, Instant now) {
        if (status != SubscriptionOrderStatus.PAYMENT_REPORTED) throw new IllegalStateException("Yalnız ödeme bildirilen sipariş reddedilebilir.");
        if (reason == null || reason.isBlank() || reason.trim().length() > 1000) throw new IllegalArgumentException("Red nedeni zorunludur.");
        status = SubscriptionOrderStatus.REJECTED; reviewedBy = Objects.requireNonNull(reviewer);
        rejectionReason = reason.trim(); reviewedAt = now; updatedAt = now;
    }

    public void cancel(Instant now) {
        if (status == SubscriptionOrderStatus.CANCELLED) return;
        if (status != SubscriptionOrderStatus.AWAITING_PAYMENT) throw new IllegalStateException("Yalnız ödeme bekleyen sipariş iptal edilebilir.");
        status = SubscriptionOrderStatus.CANCELLED; cancelledAt = now; updatedAt = now;
    }

    private static String text(String value) { return value == null || value.isBlank() ? null : value.trim(); }
    public record Receipt(String storageKey, String originalName, String contentType, long size, String sha256) {}
    public UUID getId() { return id; }
    public Organization getOrganization() { return organization; }
    public UUID getProductId() { return productId; }
    public UUID getPriceId() { return priceId; }
    public String getOrderReference() { return orderReference; }
    public SubscriptionOrderStatus getStatus() { return status; }
    public String getProductSkuSnapshot() { return productSkuSnapshot; }
    public String getProductNameSnapshot() { return productNameSnapshot; }
    public int getDurationValueSnapshot() { return durationValueSnapshot; }
    public SubscriptionDurationUnit getDurationUnitSnapshot() { return durationUnitSnapshot; }
    public BigDecimal getNetAmountSnapshot() { return netAmountSnapshot; }
    public BigDecimal getVatRateSnapshot() { return vatRateSnapshot; }
    public BigDecimal getVatAmountSnapshot() { return vatAmountSnapshot; }
    public BigDecimal getGrossAmountSnapshot() { return grossAmountSnapshot; }
    public String getCurrencySnapshot() { return currencySnapshot; }
    public String getPaymentAccountHolderSnapshot() { return paymentAccountHolderSnapshot; }
    public String getPaymentBankNameSnapshot() { return paymentBankNameSnapshot; }
    public String getPaymentIbanSnapshot() { return paymentIbanSnapshot; }
    public String getPaymentAccountDetailsSnapshot() { return paymentAccountDetailsSnapshot; }
    public String getPaymentInstructionSnapshot() { return paymentInstructionSnapshot; }
    public String getTenantNote() { return tenantNote; }
    public LocalDate getTransferDate() { return transferDate; }
    public String getSenderAccountName() { return senderAccountName; }
    public String getPaymentNote() { return paymentNote; }
    public String getReceiptStorageKey() { return receiptStorageKey; }
    public String getReceiptOriginalName() { return receiptOriginalName; }
    public String getReceiptContentType() { return receiptContentType; }
    public Long getReceiptSizeBytes() { return receiptSizeBytes; }
    public String getReceiptSha256() { return receiptSha256; }
    public Instant getSubmittedAt() { return submittedAt; }
    public Instant getReviewedAt() { return reviewedAt; }
    public UUID getReviewedBy() { return reviewedBy; }
    public String getRejectionReason() { return rejectionReason; }
    public UUID getApprovedSubscriptionId() { return approvedSubscriptionId; }
    public Instant getCancelledAt() { return cancelledAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public long getVersion() { return version; }
}
