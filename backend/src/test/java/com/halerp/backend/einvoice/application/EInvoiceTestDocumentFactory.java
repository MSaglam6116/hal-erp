package com.halerp.backend.einvoice.application;

import java.nio.charset.StandardCharsets;

final class EInvoiceTestDocumentFactory {
    private EInvoiceTestDocumentFactory() {}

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
                  <cac:AccountingSupplierParty><cac:Party>
                    <cac:PartyIdentification><cbc:ID schemeID="%s">%s</cbc:ID></cac:PartyIdentification>
                  </cac:Party></cac:AccountingSupplierParty>
                  <cac:AccountingCustomerParty><cac:Party>
                    %s
                    <cac:PartyIdentification><cbc:ID schemeID="%s">%s</cbc:ID></cac:PartyIdentification>
                  </cac:Party></cac:AccountingCustomerParty>
                </Invoice>
                """.formatted(profileId, invoiceNumber, invoiceUuid, senderScheme, senderIdentifier,
                endpoint, receiverScheme, receiverIdentifier);
        return xml.getBytes(StandardCharsets.UTF_8);
    }
}
