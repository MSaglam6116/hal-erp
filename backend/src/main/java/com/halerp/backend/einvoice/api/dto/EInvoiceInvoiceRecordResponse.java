package com.halerp.backend.einvoice.api.dto;

public record EInvoiceInvoiceRecordResponse(String id, String uuid, String status, String statusDescription,
                                            String gibStatusCode, String gibStatusDescription,
                                            String contentBase64) {}
