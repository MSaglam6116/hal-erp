package com.halerp.backend.einvoice.integration.soap;

record IzibizArchiveStatusResult(String invoiceId, String uuid, String status, String statusDescription,
                                 String emailStatus, String emailStatusDescription, String webKey) {}
