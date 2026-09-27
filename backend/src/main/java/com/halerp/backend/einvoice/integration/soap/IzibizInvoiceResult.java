package com.halerp.backend.einvoice.integration.soap;

import java.util.List;

record IzibizInvoiceResult(List<Entry> invoices) {
    record Entry(String id, String uuid, String status, String statusDescription,
                String gibStatusCode, String gibStatusDescription, String contentBase64) {}
}
