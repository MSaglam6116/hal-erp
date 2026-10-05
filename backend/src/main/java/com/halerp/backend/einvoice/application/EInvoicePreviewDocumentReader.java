package com.halerp.backend.einvoice.application;

import com.halerp.backend.einvoice.api.dto.SaleInvoicePreviewResponse;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;

/** Financial values of real documents come from the identity-validated UBL, never product defaults. */
final class EInvoicePreviewDocumentReader {
    private static final String CAC = "urn:oasis:names:specification:ubl:schema:xsd:CommonAggregateComponents-2";
    private static final String CBC = "urn:oasis:names:specification:ubl:schema:xsd:CommonBasicComponents-2";
    private EInvoicePreviewDocumentReader() {}

    static SaleInvoicePreviewResponse read(byte[] content, SaleInvoicePreviewResponse context) {
        try {
            Element invoice = EInvoiceDocumentIdentityValidator.readContent(content).getDocumentElement();
            String currency = text(invoice, CBC, "DocumentCurrencyCode");
            if (!"TRY".equals(currency)) throw invalid();
            List<SaleInvoicePreviewResponse.Line> lines = new ArrayList<>();
            for (Element line : children(invoice, CAC, "InvoiceLine")) {
                Element quantity = one(line, CBC, "InvoicedQuantity");
                Element price = one(one(line, CAC, "Price"), CBC, "PriceAmount");
                Element tax = one(line, CAC, "TaxTotal");
                Element subtotal = one(tax, CAC, "TaxSubtotal");
                Element category = one(subtotal, CAC, "TaxCategory");
                if (!"0015".equals(text(one(category, CAC, "TaxScheme"), CBC, "TaxTypeCode"))) throw invalid();
                BigDecimal gross = money(one(line, CBC, "LineExtensionAmount"), currency);
                BigDecimal vat = money(one(tax, CBC, "TaxAmount"), currency);
                String categoryRate = optionalText(category, CBC, "Percent");
                String subtotalRate = optionalText(subtotal, CBC, "Percent");
                if (categoryRate == null && subtotalRate == null) throw invalid();
                BigDecimal rate = decimal(categoryRate == null ? subtotalRate : categoryRate);
                if (subtotalRate != null && decimal(subtotalRate).compareTo(rate) != 0) throw invalid();
                if (rate.compareTo(new BigDecimal("100")) > 0
                        || gross.multiply(rate).movePointLeft(2).setScale(2, RoundingMode.HALF_UP).compareTo(vat) != 0
                        || money(one(subtotal, CBC, "TaxableAmount"), currency).compareTo(gross) != 0
                        || money(one(subtotal, CBC, "TaxAmount"), currency).compareTo(vat) != 0) throw invalid();
                Element item = one(line, CAC, "Item");
                String code = null;
                var ids = children(item, CAC, "SellersItemIdentification");
                if (!ids.isEmpty()) code = text(one(item, CAC, "SellersItemIdentification"), CBC, "ID");
                String unit = quantity.getAttribute("unitCode");
                if (unit.isBlank()) throw invalid();
                BigDecimal count = decimal(quantity.getTextContent().trim());
                BigDecimal unitPrice = decimal(price.getTextContent().trim());
                if (count.signum() <= 0 || !currency.equals(price.getAttribute("currencyID"))) throw invalid();
                lines.add(new SaleInvoicePreviewResponse.Line(lines.size()+1, code, text(item, CBC, "Name"),
                        count, unit, unitPrice, gross, rate, vat, gross.add(vat), optionalText(line, CBC, "Note")));
            }
            if (lines.isEmpty()) throw invalid();
            Element amounts = one(invoice, CAC, "LegalMonetaryTotal");
            BigDecimal extension = money(one(amounts, CBC, "LineExtensionAmount"), currency);
            BigDecimal exclusive = money(one(amounts, CBC, "TaxExclusiveAmount"), currency);
            BigDecimal inclusive = money(one(amounts, CBC, "TaxInclusiveAmount"), currency);
            BigDecimal payable = money(one(amounts, CBC, "PayableAmount"), currency);
            BigDecimal taxTotal = money(one(one(invoice, CAC, "TaxTotal"), CBC, "TaxAmount"), currency);
            if (lines.stream().map(SaleInvoicePreviewResponse.Line::grossAmount).reduce(BigDecimal.ZERO, BigDecimal::add).compareTo(extension)!=0
                    || lines.stream().map(SaleInvoicePreviewResponse.Line::vatAmount).reduce(BigDecimal.ZERO, BigDecimal::add).compareTo(taxTotal)!=0
                    || exclusive.add(taxTotal).compareTo(inclusive)!=0) throw invalid();
            var old = context.totals();
            // The current preview has no prepayments/rounding/extra XML allowance contract. Fail closed
            // rather than silently displaying unsupported adjustments as ordinary payable amounts.
            if (payable.compareTo(inclusive)!=0 || exclusive.compareTo(extension.add(old.commissionTotal())
                    .add(old.marketFeeTotal()).add(old.serviceFeeTotal()).add(old.otherChargeTotal()))!=0) throw invalid();
            var grouped = new TreeMap<BigDecimal, BigDecimal[]>();
            for (var line : lines) {
                var values = grouped.computeIfAbsent(line.vatRate(), ignored -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
                values[0]=values[0].add(line.grossAmount()); values[1]=values[1].add(line.vatAmount());
            }
            var breakdown = grouped.entrySet().stream().map(entry -> new SaleInvoicePreviewResponse.TaxBreakdown(
                    entry.getKey(), entry.getValue()[0], entry.getValue()[1])).toList();
            var totals = new SaleInvoicePreviewResponse.Totals(extension, old.commissionTotal(), old.marketFeeTotal(),
                    old.serviceFeeTotal(), old.otherChargeTotal(), old.allowanceTotal(), exclusive, taxTotal, inclusive, payable);
            String time = optionalText(invoice, CBC, "IssueTime");
            return new SaleInvoicePreviewResponse(context.saleId(), context.invoiceNumber(), context.ettn(),
                    LocalDate.parse(text(invoice, CBC, "IssueDate")), time==null?context.issueTime():LocalTime.parse(time),
                    context.documentType(), text(invoice,CBC,"ProfileID"), text(invoice,CBC,"InvoiceTypeCode"), currency,
                    context.seller(), context.buyer(), List.copyOf(lines), breakdown, totals, context.commissionAndFees(),
                    TurkishMoneyWords.toWords(payable), context.notes(), false);
        } catch (EInvoiceInvalidRequestException exception) { throw exception; }
        catch (RuntimeException exception) { throw invalid(); }
    }

    private static BigDecimal decimal(String value) {
        if (!value.matches("\\d{1,19}(?:\\.\\d{1,4})?")) throw invalid();
        return new BigDecimal(value);
    }
    private static BigDecimal money(Element element, String currency) {
        if (!currency.equals(element.getAttribute("currencyID"))) throw invalid();
        try { return decimal(element.getTextContent().trim()).setScale(2, RoundingMode.UNNECESSARY); }
        catch (ArithmeticException exception) { throw invalid(); }
    }
    private static List<Element> children(Element parent, String ns, String name) {
        var result = new ArrayList<Element>();
        for (Node node=parent.getFirstChild(); node!=null; node=node.getNextSibling()) {
            if (node instanceof Element element && ns.equals(element.getNamespaceURI()) && name.equals(element.getLocalName())) result.add(element);
        }
        return result;
    }
    private static Element one(Element parent, String ns, String name) {
        var matches=children(parent,ns,name); if(matches.size()!=1) throw invalid(); return matches.getFirst();
    }
    private static String text(Element parent,String ns,String name) {
        String value=one(parent,ns,name).getTextContent().trim(); if(value.isBlank())throw invalid(); return value;
    }
    private static String optionalText(Element parent,String ns,String name) {
        return children(parent,ns,name).isEmpty()?null:text(parent,ns,name);
    }
    private static EInvoiceInvalidRequestException invalid() {
        return new EInvoiceInvalidRequestException("Faturanın tarihsel görüntüsü için UBL tutarları eksik, tutarsız veya desteklenmeyen bir hesaplama içeriyor.");
    }
}
