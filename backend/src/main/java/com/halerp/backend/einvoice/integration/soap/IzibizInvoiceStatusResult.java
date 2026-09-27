package com.halerp.backend.einvoice.integration.soap;

record IzibizInvoiceStatusResult(String id, String uuid, String status, String statusDescription,
                                 String gibStatusCode, String gibStatusDescription, String direction) {}
