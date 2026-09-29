package com.halerp.backend.einvoice.application;

import com.halerp.backend.customer.domain.Customer;
import com.halerp.backend.einvoice.domain.EInvoiceSaleIssuanceReservation;
import com.halerp.backend.einvoice.domain.EInvoiceSubmissionStatus;
import com.halerp.backend.einvoice.persistence.EInvoiceSaleIssuanceReservationRepository;
import com.halerp.backend.einvoice.persistence.EInvoiceSubmissionRepository;
import com.halerp.backend.sale.domain.Sale;
import com.halerp.backend.sale.domain.SaleStatus;
import com.halerp.backend.sale.persistence.SaleRepository;
import com.halerp.backend.shared.security.CurrentUser;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class EInvoiceSaleIssuanceReservationService {
    static final List<EInvoiceSubmissionStatus> TERMINAL_STATUSES =
            List.of(EInvoiceSubmissionStatus.FAILED, EInvoiceSubmissionStatus.CANCELLED);

    private final SaleRepository saleRepository;
    private final EInvoiceSubmissionRepository submissionRepository;
    private final EInvoiceSaleIssuanceReservationRepository reservationRepository;
    private final CurrentUser currentUser;

    public EInvoiceSaleIssuanceReservationService(SaleRepository saleRepository,
                                                   EInvoiceSubmissionRepository submissionRepository,
                                                   EInvoiceSaleIssuanceReservationRepository reservationRepository,
                                                   CurrentUser currentUser) {
        this.saleRepository = saleRepository;
        this.submissionRepository = submissionRepository;
        this.reservationRepository = reservationRepository;
        this.currentUser = currentUser;
    }

    @Transactional
    public Reservation reserve(UUID saleId) {
        UUID organizationId = currentUser.organizationId();
        Sale sale = saleRepository.findByIdForUpdate(saleId)
                .orElseThrow(EInvoiceResourceNotFoundException::new);
        if (!sale.getOrganization().getId().equals(organizationId)) {
            throw new EInvoiceResourceNotFoundException();
        }
        if (sale.getStatus() != SaleStatus.COMPLETED) {
            throw new EInvoiceInvalidRequestException("Fatura yalnızca tamamlanmış bir satış için kesilebilir");
        }
        submissionRepository.findFirstByOrganizationIdAndSaleIdAndStatusNotInOrderByCreatedAtDesc(
                        organizationId, saleId, TERMINAL_STATUSES)
                .ifPresent(existing -> { throw currentSubmissionConflict(existing.getInvoiceNumber()); });
        if (reservationRepository.existsById(saleId)) throw reservationConflict();

        UUID token = UUID.randomUUID();
        try {
            reservationRepository.saveAndFlush(
                    new EInvoiceSaleIssuanceReservation(saleId, organizationId, token));
        } catch (DataIntegrityViolationException exception) {
            throw reservationConflict();
        }
        return new Reservation(saleId, token, customerIdentifier(sale.getCustomer()));
    }

    @Transactional
    public void release(UUID saleId, UUID reservationToken) {
        UUID organizationId = currentUser.organizationId();
        Sale sale = saleRepository.findByIdForUpdate(saleId)
                .orElseThrow(EInvoiceResourceNotFoundException::new);
        if (!sale.getOrganization().getId().equals(organizationId)) {
            throw new EInvoiceResourceNotFoundException();
        }
        reservationRepository.findBySaleIdAndOrganizationIdAndReservationToken(
                saleId, organizationId, reservationToken).ifPresent(reservationRepository::delete);
    }

    static EInvoiceConfigurationConflictException currentSubmissionConflict(String invoiceNumber) {
        return new EInvoiceConfigurationConflictException(
                "Bu satış için zaten bir e-belge gönderimi mevcut (" + invoiceNumber + ")");
    }

    private static EInvoiceConfigurationConflictException reservationConflict() {
        return new EInvoiceConfigurationConflictException(
                "Bu satış için başka bir e-belge gönderimi hazırlanıyor");
    }

    private static String customerIdentifier(Customer customer) {
        String vkn = customer.getTaxNumber();
        if (vkn != null && !vkn.isBlank()) return vkn.trim();
        String nationalId = customer.getNationalId();
        if (nationalId != null && !nationalId.isBlank()) return nationalId.trim();
        throw new EInvoiceInvalidRequestException("Müşterinin VKN/TCKN bilgisi eksik; e-belge kesilemez");
    }

    public record Reservation(UUID saleId, UUID token, String customerIdentifier) {}
}
