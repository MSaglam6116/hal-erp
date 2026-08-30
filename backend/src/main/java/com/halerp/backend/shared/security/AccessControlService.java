package com.halerp.backend.shared.security;

import com.halerp.backend.commercial.persistence.CommercialChargeDefinitionRepository;
import com.halerp.backend.customer.persistence.CustomerRepository;
import com.halerp.backend.financial.persistence.*;
import com.halerp.backend.inventory.persistence.LotRepository;
import com.halerp.backend.inventory.persistence.StockTransferRepository;
import com.halerp.backend.organization.domain.Branch;
import com.halerp.backend.organization.persistence.*;
import com.halerp.backend.producer.persistence.ProducerRepository;
import com.halerp.backend.product.persistence.ProductRepository;
import com.halerp.backend.receiving.persistence.GoodsReceiptRepository;
import com.halerp.backend.sale.persistence.SaleRepository;
import com.halerp.backend.treasury.persistence.TreasuryAccountRepository;
import com.halerp.backend.user.domain.UserBranchAccess;
import com.halerp.backend.user.domain.UserRole;
import com.halerp.backend.user.persistence.UserBranchAccessRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;
import java.util.UUID;

@Component("accessControl")
public class AccessControlService {
    private final CurrentUser currentUser;
    private final OrganizationRepository organizationRepository;
    private final CompanyRepository companyRepository;
    private final BranchRepository branchRepository;
    private final UserBranchAccessRepository branchAccessRepository;
    private final CustomerRepository customerRepository;
    private final ProducerRepository producerRepository;
    private final ProductRepository productRepository;
    private final SaleRepository saleRepository;
    private final GoodsReceiptRepository receiptRepository;
    private final LotRepository lotRepository;
    private final CustomerCollectionRepository collectionRepository;
    private final ProducerPaymentRepository paymentRepository;
    private final CommercialChargeDefinitionRepository chargeDefinitionRepository;
    private final StockTransferRepository stockTransferRepository;
    private final TreasuryAccountRepository treasuryAccountRepository;

    public AccessControlService(CurrentUser currentUser, OrganizationRepository organizationRepository,
            CompanyRepository companyRepository, BranchRepository branchRepository,
            UserBranchAccessRepository branchAccessRepository, CustomerRepository customerRepository,
            ProducerRepository producerRepository, ProductRepository productRepository,
            SaleRepository saleRepository, GoodsReceiptRepository receiptRepository, LotRepository lotRepository,
            CustomerCollectionRepository collectionRepository, ProducerPaymentRepository paymentRepository,
            CommercialChargeDefinitionRepository chargeDefinitionRepository,
            StockTransferRepository stockTransferRepository, TreasuryAccountRepository treasuryAccountRepository) {
        this.currentUser = currentUser;
        this.organizationRepository = organizationRepository;
        this.companyRepository = companyRepository;
        this.branchRepository = branchRepository;
        this.branchAccessRepository = branchAccessRepository;
        this.customerRepository = customerRepository;
        this.producerRepository = producerRepository;
        this.productRepository = productRepository;
        this.saleRepository = saleRepository;
        this.receiptRepository = receiptRepository;
        this.lotRepository = lotRepository;
        this.collectionRepository = collectionRepository;
        this.paymentRepository = paymentRepository;
        this.chargeDefinitionRepository = chargeDefinitionRepository;
        this.stockTransferRepository = stockTransferRepository;
        this.treasuryAccountRepository = treasuryAccountRepository;
    }

    @Transactional(readOnly = true)
    public boolean organization(UUID id) {
        return id != null && id.equals(currentUser.organizationId()) && organizationRepository.existsById(id);
    }

    @Transactional(readOnly = true)
    public boolean company(UUID id) {
        return companyRepository.findById(id).map(company ->
                company.getOrganization().getId().equals(currentUser.organizationId())).orElse(false);
    }

    @Transactional(readOnly = true)
    public boolean branch(UUID id) {
        return branchRepository.findById(id).map(this::mayAccessBranch).orElse(false);
    }

    @Transactional(readOnly = true)
    public boolean customer(UUID id) {
        return customerRepository.findById(id).map(value ->
                value.getOrganization().getId().equals(currentUser.organizationId())).orElse(false);
    }

    @Transactional(readOnly = true)
    public boolean producer(UUID id) {
        return producerRepository.findById(id).map(value ->
                value.getOrganization().getId().equals(currentUser.organizationId())).orElse(false);
    }

    @Transactional(readOnly = true)
    public boolean product(UUID id) {
        return productRepository.findById(id).map(value ->
                value.getOrganization().getId().equals(currentUser.organizationId())).orElse(false);
    }

    @Transactional(readOnly = true)
    public boolean sale(UUID id) {
        return saleRepository.findById(id).map(value -> mayAccessBranch(value.getBranch())).orElse(false);
    }

    @Transactional(readOnly = true)
    public boolean receipt(UUID id) {
        return receiptRepository.findById(id).map(value -> mayAccessBranch(value.getBranch())).orElse(false);
    }

    @Transactional(readOnly = true)
    public boolean lot(UUID id) {
        return lotRepository.findById(id).map(value -> mayAccessBranch(value.getBranch())).orElse(false);
    }

    @Transactional(readOnly = true)
    public boolean collection(UUID id) {
        return collectionRepository.findById(id).map(value -> mayAccessBranch(value.getBranch())).orElse(false);
    }

    @Transactional(readOnly = true)
    public boolean producerPayment(UUID id) {
        return paymentRepository.findById(id).map(value -> mayAccessBranch(value.getBranch())).orElse(false);
    }

    @Transactional(readOnly = true)
    public boolean chargeDefinition(UUID id) {
        return chargeDefinitionRepository.findById(id).map(value ->
                value.getOrganization().getId().equals(currentUser.organizationId())).orElse(false);
    }

    @Transactional(readOnly = true)
    public boolean stockTransfer(UUID id) {
        return stockTransferRepository.findById(id).map(value ->
                mayAccessBranch(value.getSourceBranch()) || mayAccessBranch(value.getDestinationBranch())).orElse(false);
    }

    @Transactional(readOnly = true)
    public boolean treasuryAccount(UUID id) {
        return treasuryAccountRepository.findById(id).map(value ->
                value.getOrganization().getId().equals(currentUser.organizationId())
                        && (value.getBranch() == null || mayAccessBranch(value.getBranch()))).orElse(false);
    }

    @Transactional(readOnly = true)
    public BranchScope branchScope(UUID requestedBranchId) {
        if (requestedBranchId != null) {
            if (!branch(requestedBranchId)) throw new AccessDeniedException("Access denied");
            return new BranchScope(false, true, List.of(requestedBranchId));
        }
        if (currentUser.hasRole(UserRole.ORG_ADMIN)) {
            return new BranchScope(true, true, List.of(currentUser.organizationId()));
        }
        List<UUID> branchIds = branchAccessRepository.findAllByUserIdOrderByBranchNameAsc(currentUser.userId())
                .stream()
                .map(UserBranchAccess::getBranch)
                .filter(branch -> branch.getCompany().getOrganization().getId().equals(currentUser.organizationId()))
                .map(Branch::getId)
                .distinct()
                .toList();
        return new BranchScope(false, !branchIds.isEmpty(),
                branchIds.isEmpty() ? List.of(currentUser.organizationId()) : branchIds);
    }

    private boolean mayAccessBranch(Branch branch) {
        if (!branch.getCompany().getOrganization().getId().equals(currentUser.organizationId())) return false;
        return currentUser.hasRole(UserRole.ORG_ADMIN)
                || branchAccessRepository.existsByUserIdAndBranchId(currentUser.userId(), branch.getId());
    }

    public record BranchScope(boolean organizationWide, boolean hasAccessibleBranches, List<UUID> branchIds) {}
}
