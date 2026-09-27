package com.halerp.backend.einvoice.application;

import com.halerp.backend.customer.domain.Customer;
import com.halerp.backend.einvoice.api.dto.EInvoiceRoutingDecisionResponse;
import com.halerp.backend.einvoice.api.dto.EInvoiceSubmissionResponse;
import com.halerp.backend.einvoice.domain.EInvoiceAccount;
import com.halerp.backend.einvoice.domain.EInvoiceDocumentType;
import com.halerp.backend.einvoice.domain.EInvoiceSubmissionStatus;
import com.halerp.backend.einvoice.domain.EInvoiceTaxpayerCheck;
import com.halerp.backend.einvoice.persistence.EInvoiceAccountRepository;
import com.halerp.backend.einvoice.persistence.EInvoiceNumberAllocator;
import com.halerp.backend.einvoice.persistence.EInvoiceSubmissionRepository;
import com.halerp.backend.sale.domain.Sale;
import com.halerp.backend.sale.domain.SaleStatus;
import com.halerp.backend.sale.persistence.SaleRepository;
import com.halerp.backend.shared.security.CurrentUser;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.Base64;
import java.util.UUID;

/**
 * The Sale-facing entry point for "detect e-Fatura vs e-Arşiv and issue accordingly" - the routing
 * behavior every Turkish e-document integrator implements against GİB's mükellef registry.
 * Core sale/customer logic never talks to Izibiz directly; it only ever reaches here.
 */
@Service
public class SaleEInvoiceIssuanceService {
    private static final String EFATURA_SERIES = "EFT";
    private static final String EARSIV_SERIES = "EAR";

    private final SaleRepository saleRepository;
    private final EInvoiceAccountRepository accountRepository;
    private final EInvoiceSubmissionRepository submissionRepository;
    private final EInvoiceTaxpayerService taxpayerService;
    private final EInvoiceSubmissionService submissionService;
    private final EInvoiceNumberAllocator numberAllocator;
    private final CurrentUser currentUser;

    public SaleEInvoiceIssuanceService(SaleRepository saleRepository, EInvoiceAccountRepository accountRepository,
                                       EInvoiceSubmissionRepository submissionRepository,
                                       EInvoiceTaxpayerService taxpayerService,
                                       EInvoiceSubmissionService submissionService,
                                       EInvoiceNumberAllocator numberAllocator, CurrentUser currentUser) {
        this.saleRepository = saleRepository;
        this.accountRepository = accountRepository;
        this.submissionRepository = submissionRepository;
        this.taxpayerService = taxpayerService;
        this.submissionService = submissionService;
        this.numberAllocator = numberAllocator;
        this.currentUser = currentUser;
    }

    /** Read-only preview: which path this sale's customer would route through, without sending anything. */
    public EInvoiceRoutingDecisionResponse decide(UUID saleId) {
        Sale sale = getSale(saleId);
        EInvoiceAccount account = defaultAccount();
        String identifier = customerIdentifier(sale.getCustomer());
        EInvoiceTaxpayerCheck check = taxpayerService.check(account, identifier);
        return toRoutingResponse(saleId, identifier, check);
    }

    public EInvoiceSubmissionResponse issue(UUID saleId, String contentBase64) {
        Sale sale = getSale(saleId);
        if (sale.getStatus() != SaleStatus.COMPLETED) {
            throw new EInvoiceInvalidRequestException("Fatura yalnızca tamamlanmış bir satış için kesilebilir");
        }
        UUID organizationId = currentUser.organizationId();
        submissionRepository.findFirstByOrganizationIdAndSaleIdOrderByCreatedAtDesc(organizationId, saleId)
                .filter(existing -> existing.getStatus() != EInvoiceSubmissionStatus.FAILED
                        && existing.getStatus() != EInvoiceSubmissionStatus.CANCELLED)
                .ifPresent(existing -> { throw new EInvoiceConfigurationConflictException(
                        "Bu satış için zaten bir e-belge gönderimi mevcut (" + existing.getInvoiceNumber() + ")"); });

        byte[] content;
        try { content = Base64.getDecoder().decode(contentBase64); }
        catch (IllegalArgumentException exception) {
            throw new EInvoiceInvalidRequestException("Invoice content must be valid Base64");
        }

        EInvoiceAccount account = defaultAccount();
        String identifier = customerIdentifier(sale.getCustomer());
        EInvoiceTaxpayerCheck check = taxpayerService.check(account, identifier);
        EInvoiceDocumentType documentType = check.isRegistered() ? EInvoiceDocumentType.EFATURA : EInvoiceDocumentType.EARSIV;
        String receiverAlias = documentType == EInvoiceDocumentType.EFATURA ? check.getGibAlias() : null;

        int year = LocalDate.now().getYear();
        String series = documentType == EInvoiceDocumentType.EFATURA ? EFATURA_SERIES : EARSIV_SERIES;
        String invoiceNumber = numberAllocator.next(organizationId, series, year);
        String invoiceUuid = UUID.randomUUID().toString();

        return submissionService.issue(account, documentType, saleId, invoiceNumber, invoiceUuid, identifier,
                receiverAlias, content);
    }

    private EInvoiceAccount defaultAccount() {
        return accountRepository.findFirstByOrganizationIdAndEnabledTrueOrderByLabelAsc(currentUser.organizationId())
                .orElseThrow(() -> new EInvoiceInvalidRequestException(
                        "Etkin bir İzibiz hesabı yapılandırılmamış. Önce İzibiz hesabını oluşturup etkinleştirin."));
    }

    private Sale getSale(UUID saleId) {
        Sale sale = saleRepository.findById(saleId).orElseThrow(EInvoiceResourceNotFoundException::new);
        if (!sale.getOrganization().getId().equals(currentUser.organizationId())) {
            throw new EInvoiceResourceNotFoundException();
        }
        return sale;
    }

    private static String customerIdentifier(Customer customer) {
        String vkn = customer.getTaxNumber();
        if (vkn != null && !vkn.isBlank()) return vkn.trim();
        String nationalId = customer.getNationalId();
        if (nationalId != null && !nationalId.isBlank()) return nationalId.trim();
        throw new EInvoiceInvalidRequestException("Müşterinin VKN/TCKN bilgisi eksik; e-belge kesilemez");
    }

    private static EInvoiceRoutingDecisionResponse toRoutingResponse(UUID saleId, String identifier,
                                                                      EInvoiceTaxpayerCheck check) {
        EInvoiceDocumentType documentType = check.isRegistered() ? EInvoiceDocumentType.EFATURA : EInvoiceDocumentType.EARSIV;
        return new EInvoiceRoutingDecisionResponse(saleId, identifier, documentType, check.isRegistered(),
                check.getGibAlias(), check.getGibTitle());
    }
}
