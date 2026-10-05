package com.halerp.backend.einvoice.application;

import java.nio.charset.StandardCharsets;

final class EInvoiceTestDocumentFactory {
    private EInvoiceTestDocumentFactory() {}

    static com.halerp.backend.einvoice.api.dto.SaleInvoicePreviewResponse preview(java.util.UUID saleId,
            com.halerp.backend.einvoice.domain.EInvoiceDocumentType type, String number, String uuid) {
        var zero = java.math.BigDecimal.ZERO.setScale(2);
        var party = new com.halerp.backend.einvoice.api.dto.SaleInvoicePreviewResponse.Party("Synthetic", "1234567890",
                null,null,null,null,null,null,"TÜRKİYE",null,null,null);
        return new com.halerp.backend.einvoice.api.dto.SaleInvoicePreviewResponse(saleId,number,uuid.toUpperCase(),
                java.time.LocalDate.of(2026,10,5),java.time.LocalTime.of(1,30),type,"TEMELFATURA","SATIS","TRY",
                party,party,java.util.List.of(),java.util.List.of(),
                new com.halerp.backend.einvoice.api.dto.SaleInvoicePreviewResponse.Totals(zero,zero,zero,zero,zero,zero,zero,zero,zero,zero),
                java.util.List.of(),TurkishMoneyWords.toWords(zero),java.util.List.of(),true);
    }

    static byte[] invoice(String invoiceNumber, String invoiceUuid, String profileId,
                          String senderIdentifier, String receiverIdentifier, String receiverAlias) {
        String senderScheme = senderIdentifier.length() == 11 ? "TCKN" : "VKN";
        String receiverScheme = receiverIdentifier.length() == 11 ? "TCKN" : "VKN";
        String endpoint = receiverAlias == null ? "" : "<cbc:EndpointID>" + receiverAlias + "</cbc:EndpointID>";
        String xml = """
                <?xml version="1.0" encoding="UTF-8"?>
                <Invoice xmlns="urn:oasis:names:specification:ubl:schema:xsd:Invoice-2"
                         xmlns:cac="urn:oasis:names:specification:ubl:schema:xsd:CommonAggregateComponents-2"
                         xmlns:cbc="urn:oasis:names:specification:ubl:schema:xsd:CommonBasicComponents-2">
                  <cbc:ProfileID>%s</cbc:ProfileID>
                  <cbc:ID>%s</cbc:ID>
                  <cbc:UUID>%s</cbc:UUID>
                  <cbc:IssueDate>2026-10-05</cbc:IssueDate><cbc:IssueTime>01:30:00</cbc:IssueTime>
                  <cbc:InvoiceTypeCode>SATIS</cbc:InvoiceTypeCode><cbc:DocumentCurrencyCode>TRY</cbc:DocumentCurrencyCode>
                  <cac:AccountingSupplierParty><cac:Party>
                    <cac:PartyIdentification><cbc:ID schemeID="%s">%s</cbc:ID></cac:PartyIdentification>
                  </cac:Party></cac:AccountingSupplierParty>
                  <cac:AccountingCustomerParty><cac:Party>
                    %s
                    <cac:PartyIdentification><cbc:ID schemeID="%s">%s</cbc:ID></cac:PartyIdentification>
                  </cac:Party></cac:AccountingCustomerParty>
                  <cac:TaxTotal><cbc:TaxAmount currencyID="TRY">20.00</cbc:TaxAmount></cac:TaxTotal>
                  <cac:LegalMonetaryTotal><cbc:LineExtensionAmount currencyID="TRY">100.00</cbc:LineExtensionAmount>
                    <cbc:TaxExclusiveAmount currencyID="TRY">100.00</cbc:TaxExclusiveAmount>
                    <cbc:TaxInclusiveAmount currencyID="TRY">120.00</cbc:TaxInclusiveAmount>
                    <cbc:PayableAmount currencyID="TRY">120.00</cbc:PayableAmount></cac:LegalMonetaryTotal>
                  <cac:InvoiceLine><cbc:ID>1</cbc:ID><cbc:InvoicedQuantity unitCode="KG">10.000</cbc:InvoicedQuantity>
                    <cbc:LineExtensionAmount currencyID="TRY">100.00</cbc:LineExtensionAmount>
                    <cac:TaxTotal><cbc:TaxAmount currencyID="TRY">20.00</cbc:TaxAmount><cac:TaxSubtotal>
                      <cbc:TaxableAmount currencyID="TRY">100.00</cbc:TaxableAmount><cbc:TaxAmount currencyID="TRY">20.00</cbc:TaxAmount>
                      <cac:TaxCategory><cbc:Percent>20.00</cbc:Percent><cac:TaxScheme><cbc:TaxTypeCode>0015</cbc:TaxTypeCode></cac:TaxScheme></cac:TaxCategory>
                    </cac:TaxSubtotal></cac:TaxTotal><cac:Item><cbc:Name>Synthetic product</cbc:Name></cac:Item>
                    <cac:Price><cbc:PriceAmount currencyID="TRY">10.0000</cbc:PriceAmount></cac:Price>
                  </cac:InvoiceLine>
                </Invoice>
                """.formatted(profileId, invoiceNumber, invoiceUuid, senderScheme, senderIdentifier,
                endpoint, receiverScheme, receiverIdentifier);
        return xml.getBytes(StandardCharsets.UTF_8);
    }
}
