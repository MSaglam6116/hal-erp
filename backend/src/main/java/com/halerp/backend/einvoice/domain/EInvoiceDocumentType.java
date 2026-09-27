package com.halerp.backend.einvoice.domain;

/**
 * GİB's e-Fatura mükellef registry decides this, not a manual choice: a customer registered for
 * e-Fatura must receive one; every other customer gets e-Arşiv instead.
 */
public enum EInvoiceDocumentType { EFATURA, EARSIV }
