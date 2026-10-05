package com.halerp.backend.einvoice.application;

import com.halerp.backend.customer.domain.Customer;
import com.halerp.backend.einvoice.api.dto.EInvoiceRoutingDecisionResponse;
import com.halerp.backend.einvoice.api.dto.EInvoiceSubmissionResponse;
import com.halerp.backend.einvoice.domain.EInvoiceAccount;
import com.halerp.backend.einvoice.domain.EInvoiceDocumentType;
import com.halerp.backend.einvoice.domain.EInvoiceTaxpayerCheck;
import com.halerp.backend.einvoice.persistence.EInvoiceAccountRepository;
import com.halerp.backend.einvoice.persistence.EInvoiceNumberAllocator;
import com.halerp.backend.sale.domain.Sale;
import com.halerp.backend.sale.persistence.SaleRepository;
import com.halerp.backend.shared.security.CurrentUser;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;

/**
 * The Sale-facing entry point for "detect e-Fatura vs e-Arşiv and issue accordingly" - the routing
 * behavior every Turkish e-document integrator implements against GİB's mükellef registry.
 * Core sale/customer logic never talks to Izibiz directly; it only ever reaches here.
 */
@Service
public class SaleEInvoiceIssuanceService {
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Europe/Istanbul");
    private final SaleRepository saleRepository;
    private final EInvoiceAccountRepository accountRepository;
    private final EInvoiceSaleIssuanceReservationService reservationService;
    private final EInvoiceTaxpayerService taxpayerService;
    private final EInvoiceSubmissionService submissionService;
    private final CurrentUser currentUser;
    private final ObjectProvider<MockEInvoiceAccountSeeder> mockAccountSeeder;
    private final EInvoiceNumberAllocator numberAllocator;
    private final Clock clock;

    public SaleEInvoiceIssuanceService(SaleRepository saleRepository, EInvoiceAccountRepository accountRepository,
                                       EInvoiceSaleIssuanceReservationService reservationService,
                                       EInvoiceTaxpayerService taxpayerService,
                                       EInvoiceSubmissionService submissionService,
                                       EInvoiceNumberAllocator numberAllocator, CurrentUser currentUser,
                                       ObjectProvider<MockEInvoiceAccountSeeder> mockAccountSeeder, Clock clock) {
        this.saleRepository = saleRepository;
        this.accountRepository = accountRepository;
        this.reservationService = reservationService;
        this.taxpayerService = taxpayerService;
        this.submissionService = submissionService;
        this.mockAccountSeeder = mockAccountSeeder;
        this.numberAllocator = numberAllocator;
        this.currentUser = currentUser;
        this.clock = clock;
    }

    /** Read-only preview: which path this sale's customer would route through, without sending anything. */
    public EInvoiceRoutingDecisionResponse decide(UUID saleId) {
        Sale sale = getSale(saleId);
        EInvoiceAccount account = defaultAccountFor(saleId);
        String identifier = customerIdentifier(sale.getCustomer());
        EInvoiceTaxpayerCheck check = taxpayerService.check(account, identifier);
        return toRoutingResponse(saleId, identifier, check);
    }

    public EInvoiceSubmissionResponse issue(UUID saleId, String contentBase64) {
        byte[] content;
        if (contentBase64 == null || contentBase64.isBlank()) {
            if (mockAccountSeeder.getIfAvailable() == null) {
                throw new EInvoiceInvalidRequestException("Gerçek sağlayıcı için UBL-TR XML içeriği gereklidir.");
            }
            content = null;
        } else {
            try { content = Base64.getDecoder().decode(contentBase64); }
            catch (IllegalArgumentException exception) {
                throw new EInvoiceInvalidRequestException("Invoice content must be valid Base64");
            }
        }
        EInvoiceAccount account = defaultAccountFor(saleId);
        EInvoiceSaleIssuanceReservationService.Reservation reservation = reservationService.reserve(saleId);
        EInvoiceDocumentType documentType;
        String receiverAlias;
        try {
            String identifier = reservation.customerIdentifier();
            EInvoiceTaxpayerCheck check = taxpayerService.check(account, identifier);
            documentType = check.isRegistered()
                    ? EInvoiceDocumentType.EFATURA : EInvoiceDocumentType.EARSIV;
            receiverAlias = documentType == EInvoiceDocumentType.EFATURA ? check.getGibAlias() : null;
            if (content == null) {
                content = mockDocument(account, documentType, reservation.customerIdentifier(), receiverAlias);
            }
        } catch (RuntimeException exception) {
            reservationService.release(saleId, reservation.token());
            throw exception;
        }
        return submissionService.issueReserved(account, documentType, saleId, reservation.token(),
                reservation.customerIdentifier(), receiverAlias, content);
    }

    private EInvoiceAccount defaultAccountFor(UUID saleId) {
        Sale sale = getSale(saleId);
        MockEInvoiceAccountSeeder seeder = mockAccountSeeder.getIfAvailable();
        var existing = accountRepository.findEligibleForCompany(currentUser.organizationId(),
                sale.getCompany().getId(), seeder != null);
        if (existing.size() > 1) {
            throw new EInvoiceConfigurationConflictException("Şirket için birden fazla etkin gönderici hesabı var.");
        }
        if (existing.size() == 1) return existing.getFirst();
        if (seeder != null) {
            // Mock-provider mode: lazily materialise a placeholder account so demos work without a
            // separate "set up İzibiz account" step. A real integrator provider leaves the seeder bean
            // disabled, so the operator still has to configure a live account first.
            seeder.ensureAccountFor(currentUser.organization(), sale.getCompany().getTaxNumber());
            var seeded = accountRepository.findEligibleForCompany(currentUser.organizationId(),
                    sale.getCompany().getId(), true);
            if (seeded.size() == 1) return seeded.getFirst();
            throw new EInvoiceInvalidRequestException("Şirketin gönderici kimliği doğrulanamadı veya başka bir şirketle çakışıyor.");
        }
        throw new EInvoiceInvalidRequestException(
                "Etkin bir e-Fatura hesabı yapılandırılmamış. Önce hesabı oluşturup etkinleştirin.");
    }

    /** Demo identity envelope only: it still passes the ordinary identity validator, never a fiscal UBL generator. */
    private byte[] mockDocument(EInvoiceAccount account, EInvoiceDocumentType documentType,
                                String receiverIdentifier, String receiverAlias) {
        String series = documentType == EInvoiceDocumentType.EFATURA ? "EFT" : "EAR";
        String number = numberAllocator.next(currentUser.organizationId(), series,
                LocalDate.now(clock.withZone(BUSINESS_ZONE)).getYear());
        String senderIdentifier = account.getSenderVkn();
        String xml = """
                <Invoice xmlns="urn:oasis:names:specification:ubl:schema:xsd:Invoice-2"
                  xmlns:cbc="urn:oasis:names:specification:ubl:schema:xsd:CommonBasicComponents-2"
                  xmlns:cac="urn:oasis:names:specification:ubl:schema:xsd:CommonAggregateComponents-2">
                  <cbc:ProfileID>%s</cbc:ProfileID><cbc:ID>%s</cbc:ID><cbc:UUID>%s</cbc:UUID>
                  <cbc:Note>MOCK: İmzalanmamış, mali belge olmayan demo kaydı.</cbc:Note>
                  <cac:AccountingSupplierParty><cac:Party><cac:PartyIdentification>
                    <cbc:ID schemeID="%s">%s</cbc:ID>
                  </cac:PartyIdentification></cac:Party></cac:AccountingSupplierParty>
                  <cac:AccountingCustomerParty><cac:Party>%s<cac:PartyIdentification>
                    <cbc:ID schemeID="%s">%s</cbc:ID>
                  </cac:PartyIdentification></cac:Party></cac:AccountingCustomerParty>
                </Invoice>
                """.formatted(documentType == EInvoiceDocumentType.EFATURA ? "TEMELFATURA" : "EARSIVFATURA",
                xmlText(number), UUID.randomUUID(), senderIdentifier.length() == 11 ? "TCKN" : "VKN",
                xmlText(senderIdentifier), receiverAlias == null ? "" : "<cbc:EndpointID>" + xmlText(receiverAlias)
                        + "</cbc:EndpointID>", receiverIdentifier.length() == 11 ? "TCKN" : "VKN",
                xmlText(receiverIdentifier));
        return xml.getBytes(StandardCharsets.UTF_8);
    }

    private static String xmlText(String value) {
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&apos;");
    }

    private Sale getSale(UUID saleId) {
        Sale sale = saleRepository.findForEInvoice(saleId, currentUser.organizationId())
                .orElseThrow(EInvoiceResourceNotFoundException::new);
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
