package com.halerp.backend.hks.domain;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * An effective-dated hal rüsumu rate for one {@link HksRusumSaleLocation}, per 5957 sayılı Kanun m.8
 * and Yönetmelik m.44. Deliberately <strong>not</strong> tenant-scoped: the rate is set by national
 * law (adjustable only by Cumhurbaşkanı kararı per Kanun m.8/1 son cümle), identical for every
 * organization, not a per-tenant configuration choice.
 *
 * <p>Rows are effective-dated and never mutated once a calculation may have used them - a later rate
 * change is a new row with a later {@code effectiveFrom}, so historical {@link HksRusumAssessment}
 * snapshots (which record the exact rate applied) are never rewritten by it. {@code sourceCitation}
 * is mandatory: every row must trace to a specific legal provision, never an assumed or invented
 * figure.</p>
 */
@Entity
@Table(name = "hks_rusum_rate_schedules")
public class HksRusumRateSchedule {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @Enumerated(EnumType.STRING) @Column(name = "sale_location", nullable = false, length = 20)
    private HksRusumSaleLocation saleLocation;
    @Column(name = "rate_percentage", nullable = false, precision = 7, scale = 4) private BigDecimal ratePercentage;
    @Column(name = "lab_discount_multiplier", nullable = false, precision = 4, scale = 3) private BigDecimal labDiscountMultiplier;
    @Column(name = "effective_from", nullable = false) private LocalDate effectiveFrom;
    @Column(name = "effective_to") private LocalDate effectiveTo;
    @Column(name = "source_citation", nullable = false, length = 500) private String sourceCitation;
    @Column(name = "verification_note", nullable = false, length = 1000) private String verificationNote;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;

    protected HksRusumRateSchedule() {}

    /**
     * @param verificationNote mandatory, honest statement of how confidently this rate is known to
     *        be currently in force - e.g. that no search for a superseding Cumhurbaşkanı Kararı was
     *        conclusive, so absence of a found decision is not proof none exists. Never a claim of
     *        certainty this codebase cannot back up.
     */
    public HksRusumRateSchedule(HksRusumSaleLocation saleLocation, BigDecimal ratePercentage,
            BigDecimal labDiscountMultiplier, LocalDate effectiveFrom, LocalDate effectiveTo, String sourceCitation,
            String verificationNote) {
        if (saleLocation == null) throw new IllegalArgumentException("Sale location is required");
        if (ratePercentage == null || ratePercentage.signum() <= 0 || ratePercentage.compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new IllegalArgumentException("Rate percentage must be between 0 and 100");
        }
        if (labDiscountMultiplier == null || labDiscountMultiplier.signum() <= 0
                || labDiscountMultiplier.compareTo(BigDecimal.ONE) > 0) {
            throw new IllegalArgumentException("Lab discount multiplier must be between 0 and 1");
        }
        if (effectiveFrom == null) throw new IllegalArgumentException("Effective-from date is required");
        if (effectiveTo != null && effectiveTo.isBefore(effectiveFrom)) {
            throw new IllegalArgumentException("Effective-to date cannot precede effective-from date");
        }
        if (sourceCitation == null || sourceCitation.isBlank()) {
            throw new IllegalArgumentException("A legal source citation is required");
        }
        if (verificationNote == null || verificationNote.isBlank()) {
            throw new IllegalArgumentException("A verification note is required");
        }
        this.saleLocation = saleLocation;
        this.ratePercentage = ratePercentage;
        this.labDiscountMultiplier = labDiscountMultiplier;
        this.effectiveFrom = effectiveFrom;
        this.effectiveTo = effectiveTo;
        this.sourceCitation = sourceCitation.trim();
        this.verificationNote = verificationNote.trim();
    }

    @PrePersist void onCreate() { createdAt = Instant.now(); }

    public UUID getId() { return id; }
    public HksRusumSaleLocation getSaleLocation() { return saleLocation; }
    public BigDecimal getRatePercentage() { return ratePercentage; }
    public BigDecimal getLabDiscountMultiplier() { return labDiscountMultiplier; }
    public LocalDate getEffectiveFrom() { return effectiveFrom; }
    public LocalDate getEffectiveTo() { return effectiveTo; }
    public String getSourceCitation() { return sourceCitation; }
    public String getVerificationNote() { return verificationNote; }
    public Instant getCreatedAt() { return createdAt; }
}
