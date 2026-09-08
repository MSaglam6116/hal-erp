package com.halerp.backend.platform.domain;

import jakarta.persistence.*;
import java.math.*;
import java.time.*;
import java.util.*;

@Entity
@Table(name = "platform_product_prices")
public class PlatformProductPrice {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @Column(name = "product_id", nullable = false, updatable = false) private UUID productId;
    @Column(name = "net_amount", nullable = false, precision = 19, scale = 2, updatable = false) private BigDecimal netAmount;
    @Column(name = "vat_rate", nullable = false, precision = 5, scale = 2, updatable = false) private BigDecimal vatRate;
    @Column(nullable = false, length = 3, updatable = false) private String currency;
    @Column(name = "valid_from", nullable = false, updatable = false) private LocalDate validFrom;
    @Column(name = "valid_until") private LocalDate validUntil;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "created_by", updatable = false) private UUID createdBy;
    protected PlatformProductPrice() {}
    public PlatformProductPrice(UUID productId, BigDecimal netAmount, BigDecimal vatRate, String currency,
                                LocalDate validFrom, LocalDate validUntil, UUID actor, Instant now) {
        if (netAmount == null || vatRate == null || netAmount.signum() < 0 || vatRate.signum() < 0
                || vatRate.compareTo(new BigDecimal("100")) > 0 || netAmount.precision() - netAmount.scale() > 17
                || !"TRY".equals(currency) || validFrom == null || (validUntil != null && !validUntil.isAfter(validFrom))) {
            throw new IllegalArgumentException("Fiyat, KDV veya geçerlilik tarihleri geçersiz.");
        }
        this.productId = Objects.requireNonNull(productId);
        this.netAmount = netAmount.setScale(2, RoundingMode.UNNECESSARY);
        this.vatRate = vatRate.setScale(2, RoundingMode.UNNECESSARY);
        this.currency = currency; this.validFrom = validFrom; this.validUntil = validUntil;
        this.createdBy = actor; this.createdAt = now;
    }
    public boolean effectiveOn(LocalDate date) { return !date.isBefore(validFrom) && (validUntil == null || date.isBefore(validUntil)); }
    public boolean overlaps(LocalDate from, LocalDate until) {
        return (validUntil == null || from.isBefore(validUntil)) && (until == null || validFrom.isBefore(until));
    }
    public void closeAt(LocalDate until) {
        if (validUntil != null || !until.isAfter(validFrom)) throw new IllegalArgumentException("Mevcut fiyat dönemi değiştirilemez.");
        validUntil = until;
    }
    public BigDecimal grossAmount() { return netAmount.multiply(BigDecimal.ONE.add(vatRate.movePointLeft(2))).setScale(2, RoundingMode.HALF_UP); }
    public UUID getId() { return id; }
    public UUID getProductId() { return productId; }
    public BigDecimal getNetAmount() { return netAmount; }
    public BigDecimal getVatRate() { return vatRate; }
    public String getCurrency() { return currency; }
    public LocalDate getValidFrom() { return validFrom; }
    public LocalDate getValidUntil() { return validUntil; }
    public Instant getCreatedAt() { return createdAt; }
}
