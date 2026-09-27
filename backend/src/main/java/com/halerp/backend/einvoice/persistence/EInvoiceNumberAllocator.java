package com.halerp.backend.einvoice.persistence;

import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.UUID;

/**
 * Atomic per-organization, per-series, per-year counter for Izibiz's 16-char document number format
 * (3-char series prefix + 4-digit year + 9-digit sequence, e.g. {@code EFT2026000000001}). See
 * dev.izibiz.com.tr's "Belge Numarası Yönetimi": each series must restart at 1 every year and stay
 * strictly sequential within itself - exactly what the single atomic UPSERT below guarantees under
 * concurrent sales.
 */
@Repository
public class EInvoiceNumberAllocator {
    private final EntityManager entityManager;
    public EInvoiceNumberAllocator(EntityManager entityManager) { this.entityManager = entityManager; }

    public String next(UUID organizationId, String seriesPrefix, int seriesYear) {
        Object allocated = entityManager.createNativeQuery("""
                INSERT INTO einvoice_number_sequences (id, organization_id, series_prefix, series_year, current_value, updated_at)
                VALUES (:id, :organizationId, :seriesPrefix, :seriesYear, 1, :now)
                ON CONFLICT (organization_id, series_prefix, series_year)
                DO UPDATE SET current_value = einvoice_number_sequences.current_value + 1, updated_at = :now
                RETURNING current_value
                """)
                .setParameter("id", UUID.randomUUID())
                .setParameter("organizationId", organizationId)
                .setParameter("seriesPrefix", seriesPrefix)
                .setParameter("seriesYear", seriesYear)
                .setParameter("now", Instant.now())
                .getSingleResult();
        long sequence = ((Number) allocated).longValue();
        return "%s%04d%09d".formatted(seriesPrefix, seriesYear, sequence);
    }
}
