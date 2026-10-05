package com.halerp.backend.einvoice.application;

import com.halerp.backend.commercial.domain.CommercialChargeType;
import com.halerp.backend.commercial.domain.CommercialEffect;
import com.halerp.backend.commercial.domain.SaleCharge;
import com.halerp.backend.commercial.persistence.SaleChargeRepository;
import com.halerp.backend.customer.domain.Customer;
import com.halerp.backend.einvoice.api.dto.SaleInvoicePreviewResponse;
import com.halerp.backend.einvoice.domain.EInvoiceDocumentType;
import com.halerp.backend.einvoice.domain.EInvoiceSubmission;
import com.halerp.backend.einvoice.persistence.EInvoiceSubmissionRepository;
import com.halerp.backend.organization.domain.Branch;
import com.halerp.backend.organization.domain.Company;
import com.halerp.backend.product.domain.Product;
import com.halerp.backend.product.persistence.ProductRepository;
import com.halerp.backend.sale.domain.Sale;
import com.halerp.backend.sale.domain.SaleItem;
import com.halerp.backend.sale.persistence.SaleItemRepository;
import com.halerp.backend.sale.persistence.SaleRepository;
import com.halerp.backend.shared.security.CurrentUser;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Builds a GIB-style printable invoice snapshot from a Sale and its commercial charges. The
 * commission-house (hal) layout is the primary driver: product lines keep their own KDV at each
 * product's {@code defaultVatRate}, while commission, rüsum (market fee) and service fees are
 * grouped underneath as separate blocks so the printed invoice matches how a hal invoice is
 * expected to read. VAT is applied to each product line's gross amount only - commission/rüsum
 * net amounts carry their own KDV only when the commercial charge definition says so, which the
 * current charge model does not expose yet, so this preview treats charges as KDV-exempt and
 * surfaces them above the KDV breakdown. That matches the real-world practice for most hal
 * commission charges on müstahsil-side invoices.
 */
@Service
public class SaleInvoicePreviewService {

    private final SaleRepository saleRepository;
    private final SaleItemRepository saleItemRepository;
    private final SaleChargeRepository saleChargeRepository;
    private final ProductRepository productRepository;
    private final EInvoiceSubmissionRepository submissionRepository;
    private final CurrentUser currentUser;
    private final String providerMode;

    public SaleInvoicePreviewService(SaleRepository saleRepository, SaleItemRepository saleItemRepository,
                                     SaleChargeRepository saleChargeRepository, ProductRepository productRepository,
                                     EInvoiceSubmissionRepository submissionRepository, CurrentUser currentUser,
                                     @Value("${halerp.einvoice.provider:izibiz}") String providerMode) {
        this.saleRepository = saleRepository;
        this.saleItemRepository = saleItemRepository;
        this.saleChargeRepository = saleChargeRepository;
        this.productRepository = productRepository;
        this.submissionRepository = submissionRepository;
        this.currentUser = currentUser;
        this.providerMode = providerMode;
    }

    @Transactional(readOnly = true)
    public SaleInvoicePreviewResponse preview(UUID saleId) {
        Sale sale = saleRepository.findById(saleId).orElseThrow(EInvoiceResourceNotFoundException::new);
        if (!sale.getOrganization().getId().equals(currentUser.organizationId())) {
            throw new EInvoiceResourceNotFoundException();
        }
        Optional<EInvoiceSubmission> submission = submissionRepository.findFirstByOrganizationIdAndSaleIdOrderByCreatedAtDesc(
                currentUser.organizationId(), saleId);
        if (submission.isPresent()) {
            EInvoiceSubmission document = submission.get();
            if (document.getIssuedPreview() != null) return document.getIssuedPreview();
            if (document.getPreviewIntent() != null) return document.getPreviewIntent();
            throw new EInvoiceConfigurationConflictException(
                    "Bu e-belgenin tarihsel fatura görüntüsü mevcut değil. Güncel ürün KDV değerleriyle yeniden oluşturulamaz.");
        }
        return capture(sale, deriveDocumentTypeFromCustomer(sale.getCustomer()), "(önizleme)", UUID.randomUUID().toString());
    }

    /** Called inside the owned pending-submission transaction, before any provider send. */
    public SaleInvoicePreviewResponse capture(Sale sale, EInvoiceDocumentType documentType,
                                              String invoiceNumber, String ettn) {
        UUID saleId = sale.getId();
        if (!sale.getOrganization().getId().equals(currentUser.organizationId())) {
            throw new EInvoiceResourceNotFoundException();
        }
        List<SaleItem> items = saleItemRepository.findAllBySaleIdOrderById(saleId);
        List<SaleCharge> charges = saleChargeRepository.findAllBySaleIdInOrderByCreatedAtAscIdAsc(List.of(saleId));
        Map<UUID, Product> productLookup = productRepository.findAllById(
                items.stream().map(item -> item.getProduct().getId()).collect(Collectors.toSet())).stream()
                .collect(Collectors.toMap(Product::getId, product -> product));

        List<SaleInvoicePreviewResponse.Line> lines = buildLines(items, productLookup);
        BigDecimal commissionTotal = sumBySignedAmount(charges, CommercialChargeType.COMMISSION);
        BigDecimal marketFeeTotal = sumBySignedAmount(charges, CommercialChargeType.MARKET_FEE);
        BigDecimal serviceFeeTotal = sumBySignedAmount(charges, CommercialChargeType.SERVICE_FEE);
        BigDecimal otherChargeTotal = sumBySignedAmount(charges, CommercialChargeType.OTHER);
        BigDecimal allowanceTotal = charges.stream().filter(c -> c.getEffect() == CommercialEffect.DEDUCT)
                .map(SaleCharge::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal lineExtension = lines.stream().map(SaleInvoicePreviewResponse.Line::grossAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        List<SaleInvoicePreviewResponse.TaxBreakdown> taxBreakdown = buildTaxBreakdown(lines);
        BigDecimal taxTotal = taxBreakdown.stream().map(SaleInvoicePreviewResponse.TaxBreakdown::taxAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal chargeSigned = commissionTotal.add(marketFeeTotal).add(serviceFeeTotal).add(otherChargeTotal);
        BigDecimal taxExclusive = lineExtension.add(chargeSigned);
        BigDecimal taxInclusive = taxExclusive.add(taxTotal);
        BigDecimal payable = taxInclusive;

        String scenario = documentType == EInvoiceDocumentType.EFATURA ? "TEMELFATURA" : "EARSIVFATURA";
        LocalDate issueDate = sale.getSaleDate();
        LocalTime issueTime = sale.getCreatedAt().atZone(ZoneId.of("Europe/Istanbul")).toLocalTime().withNano(0);

        return new SaleInvoicePreviewResponse(saleId, invoiceNumber, ettn.toUpperCase(Locale.ROOT), issueDate, issueTime,
                documentType, scenario, "SATIS", "TRY",
                sellerParty(sale.getCompany(), sale.getBranch()),
                buyerParty(sale.getCustomer()),
                lines,
                taxBreakdown,
                new SaleInvoicePreviewResponse.Totals(lineExtension, commissionTotal, marketFeeTotal, serviceFeeTotal,
                        otherChargeTotal, allowanceTotal, taxExclusive, taxTotal, taxInclusive, payable),
                charges.stream().map(SaleInvoicePreviewService::toChargeDto).toList(),
                TurkishMoneyWords.toWords(payable),
                invoiceNotes(documentType, sale.getNotes()),
                "mock".equalsIgnoreCase(providerMode));
    }

    private static EInvoiceDocumentType deriveDocumentTypeFromCustomer(Customer customer) {
        String tax = customer.getTaxNumber();
        if (tax != null && tax.length() == 10) return EInvoiceDocumentType.EFATURA;
        return EInvoiceDocumentType.EARSIV;
    }

    private static List<SaleInvoicePreviewResponse.Line> buildLines(List<SaleItem> items, Map<UUID, Product> productLookup) {
        List<SaleInvoicePreviewResponse.Line> result = new ArrayList<>(items.size());
        int row = 1;
        for (SaleItem item : items) {
            Product product = productLookup.get(item.getProduct().getId());
            BigDecimal vatRate = product == null ? new BigDecimal("20.00") : product.getDefaultVatRate();
            BigDecimal gross = item.getLineTotal().setScale(2, RoundingMode.HALF_UP);
            BigDecimal vat = gross.multiply(vatRate).movePointLeft(2).setScale(2, RoundingMode.HALF_UP);
            result.add(new SaleInvoicePreviewResponse.Line(
                    row++, product == null ? null : product.getCode(),
                    product == null ? item.getProduct().getId().toString() : product.getName(),
                    item.getQuantity().setScale(3, RoundingMode.HALF_UP), item.getUnit().name(),
                    item.getUnitPrice().setScale(4, RoundingMode.HALF_UP), gross, vatRate, vat,
                    gross.add(vat), item.getNotes()));
        }
        return result;
    }

    private static List<SaleInvoicePreviewResponse.TaxBreakdown> buildTaxBreakdown(List<SaleInvoicePreviewResponse.Line> lines) {
        Map<BigDecimal, BigDecimal[]> grouped = new TreeMap<>();
        for (SaleInvoicePreviewResponse.Line line : lines) {
            BigDecimal rate = line.vatRate();
            BigDecimal[] acc = grouped.computeIfAbsent(rate, key -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
            acc[0] = acc[0].add(line.grossAmount());
            acc[1] = acc[1].add(line.vatAmount());
        }
        return grouped.entrySet().stream()
                .map(entry -> new SaleInvoicePreviewResponse.TaxBreakdown(entry.getKey(),
                        entry.getValue()[0], entry.getValue()[1]))
                .toList();
    }

    private static BigDecimal sumBySignedAmount(List<SaleCharge> charges, CommercialChargeType type) {
        return charges.stream().filter(c -> c.getChargeType() == type).map(SaleCharge::getSignedAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static SaleInvoicePreviewResponse.Charge toChargeDto(SaleCharge charge) {
        return new SaleInvoicePreviewResponse.Charge(charge.getChargeCode(), charge.getChargeName(),
                charge.getChargeType().name(), charge.getCalculationType().name(), charge.getEffect().name(),
                charge.getRate(), charge.getFixedAmount(), charge.getBaseAmount(), charge.getAmount(),
                charge.getSignedAmount());
    }

    private static SaleInvoicePreviewResponse.Party sellerParty(Company company, Branch branch) {
        String name = company.getLegalName() != null && !company.getLegalName().isBlank()
                ? company.getLegalName() : company.getName();
        String address = joinNonBlank(branch.getAddress(), branch.getDistrict(), branch.getCity());
        return new SaleInvoicePreviewResponse.Party(name, company.getTaxNumber(), company.getTaxOffice(),
                null, null, address, branch.getDistrict(), branch.getCity(), "TÜRKİYE",
                blankToNull(company.getPhone()), blankToNull(company.getEmail()), null);
    }

    private static SaleInvoicePreviewResponse.Party buyerParty(Customer customer) {
        String identifier = customer.getTaxNumber() != null && !customer.getTaxNumber().isBlank()
                ? customer.getTaxNumber() : customer.getNationalId();
        String address = joinNonBlank(customer.getAddress(), customer.getDistrict(), customer.getCity());
        return new SaleInvoicePreviewResponse.Party(customer.getName(), identifier, customer.getTaxOffice(),
                null, null, address, customer.getDistrict(), customer.getCity(), "TÜRKİYE",
                blankToNull(customer.getPhone()), blankToNull(customer.getEmail()), null);
    }

    private static List<String> invoiceNotes(EInvoiceDocumentType documentType, String saleNotes) {
        List<String> notes = new ArrayList<>();
        if (documentType == EInvoiceDocumentType.EARSIV) {
            notes.add("e-Arşiv izni kapsamında elektronik ortamda iletilmiştir.");
        }
        notes.add("İrsaliye yerine geçer.");
        if (saleNotes != null && !saleNotes.isBlank()) notes.add(saleNotes.trim());
        return notes;
    }

    private static String joinNonBlank(String... parts) {
        StringBuilder sb = new StringBuilder();
        for (String part : parts) {
            if (part == null || part.isBlank()) continue;
            if (sb.length() > 0) sb.append(" · ");
            sb.append(part.trim());
        }
        return sb.length() == 0 ? null : sb.toString();
    }

    private static String blankToNull(String value) { return value == null || value.isBlank() ? null : value.trim(); }
    public boolean isMockMode() { return "mock".equalsIgnoreCase(providerMode); }
}
