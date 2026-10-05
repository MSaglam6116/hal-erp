package com.halerp.backend.einvoice.api.dto;

import com.halerp.backend.einvoice.domain.EInvoiceDocumentType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

/**
 * Platform-agnostic snapshot of what a GIB e-document would look like for a given Sale, drawn
 * entirely from HAL ERP's own data. The frontend renders this directly into a GIB-style printable
 * invoice (see {@code SaleInvoicePreviewPage}); no provider-specific fields leak in. A real
 * integrator adapter later serializes the same shape to UBL-TR XML.
 */
public record SaleInvoicePreviewResponse(
        UUID saleId,
        String invoiceNumber,
        String ettn,
        LocalDate issueDate,
        LocalTime issueTime,
        EInvoiceDocumentType documentType,
        String scenario,
        String invoiceTypeCode,
        String currencyCode,
        Party seller,
        Party buyer,
        List<Line> lines,
        List<TaxBreakdown> taxBreakdown,
        Totals totals,
        List<Charge> commissionAndFees,
        String amountInWords,
        List<String> notes,
        boolean mockProvider
) {
    public SaleInvoicePreviewResponse {
        lines = List.copyOf(lines);
        taxBreakdown = List.copyOf(taxBreakdown);
        commissionAndFees = List.copyOf(commissionAndFees);
        notes = List.copyOf(notes);
    }
    public record Party(
            String name,
            String taxNumber,
            String taxOffice,
            String tradeRegistryNumber,
            String mersisNumber,
            String address,
            String district,
            String city,
            String country,
            String phone,
            String email,
            String website
    ) {}

    public record Line(
            int rowNumber,
            String productCode,
            String productName,
            BigDecimal quantity,
            String unit,
            BigDecimal unitPrice,
            BigDecimal grossAmount,
            BigDecimal vatRate,
            BigDecimal vatAmount,
            BigDecimal lineTotalInclVat,
            String notes
    ) {}

    public record TaxBreakdown(BigDecimal vatRate, BigDecimal taxableAmount, BigDecimal taxAmount) {}

    public record Totals(
            BigDecimal lineExtensionAmount,
            BigDecimal commissionTotal,
            BigDecimal marketFeeTotal,
            BigDecimal serviceFeeTotal,
            BigDecimal otherChargeTotal,
            BigDecimal allowanceTotal,
            BigDecimal taxExclusiveAmount,
            BigDecimal taxTotal,
            BigDecimal taxInclusiveAmount,
            BigDecimal payableAmount
    ) {}

    /**
     * One row in the "ücretler ve komisyonlar" block beneath the line table. Keeps the signed
     * amount so the printable view can render deductions in red parentheses the way an invoice
     * reader expects.
     */
    public record Charge(
            String code,
            String name,
            String chargeType,
            String calculationType,
            String effect,
            BigDecimal rate,
            BigDecimal fixedAmount,
            BigDecimal baseAmount,
            BigDecimal amount,
            BigDecimal signedAmount
    ) {}
}
