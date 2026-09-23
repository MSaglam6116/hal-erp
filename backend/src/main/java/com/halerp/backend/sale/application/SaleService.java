package com.halerp.backend.sale.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.AuditAction;
import com.halerp.backend.audit.domain.AuditEntityType;
import com.halerp.backend.commercial.api.dto.SaleChargeResponse;
import com.halerp.backend.commercial.application.*;
import com.halerp.backend.commercial.domain.*;
import com.halerp.backend.commercial.persistence.SaleChargeRepository;
import com.halerp.backend.customer.application.CustomerNotFoundException;
import com.halerp.backend.customer.application.CustomerRiskService;
import com.halerp.backend.customer.domain.Customer;
import com.halerp.backend.customer.persistence.CustomerRepository;
import com.halerp.backend.financial.application.FinancialLedgerService;
import com.halerp.backend.financial.domain.FinancialMovementType;
import com.halerp.backend.financial.domain.FinancialPartyType;
import com.halerp.backend.inventory.domain.*;
import com.halerp.backend.inventory.persistence.*;
import com.halerp.backend.organization.application.BranchNotFoundException;
import com.halerp.backend.organization.domain.*;
import com.halerp.backend.organization.persistence.BranchRepository;
import com.halerp.backend.product.application.ProductNotFoundException;
import com.halerp.backend.product.domain.Product;
import com.halerp.backend.product.persistence.ProductRepository;
import com.halerp.backend.sale.api.dto.*;
import com.halerp.backend.sale.domain.*;
import com.halerp.backend.sale.persistence.*;
import com.halerp.backend.shared.application.InvalidDateRangeException;
import com.halerp.backend.shared.domain.UnitOfMeasure;
import com.halerp.backend.shared.security.AccessControlService;
import com.halerp.backend.shared.security.CurrentUser;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.domain.Specification;

import java.math.*;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class SaleService {
    private static final String ALLOCATION_REFERENCE = "SALE_ITEM_ALLOCATION";
    private static final String REVERSAL_REFERENCE = "SALE_MOVEMENT_REVERSAL";
    private static final BigDecimal ZERO_QUANTITY = new BigDecimal("0.000");

    private final SaleRepository saleRepository;
    private final SaleItemRepository itemRepository;
    private final SaleItemLotAllocationRepository allocationRepository;
    private final BranchRepository branchRepository;
    private final CustomerRepository customerRepository;
    private final ProductRepository productRepository;
    private final LotRepository lotRepository;
    private final InventoryMovementRepository movementRepository;
    private final SaleChargeRepository saleChargeRepository;
    private final CommercialRuleResolver commercialRuleResolver;
    private final CommercialChargeCalculationService commercialCalculationService;
    private final ManualCommercialRuleService manualRuleService;
    private final FinancialLedgerService financialLedgerService;
    private final AuditService auditService;
    private final CurrentUser currentUser;
    private final AccessControlService accessControl;
    private final CustomerRiskService customerRiskService;
    private final com.halerp.backend.settlement.application.ProducerSettlementService producerSettlementService;

    public SaleService(SaleRepository saleRepository, SaleItemRepository itemRepository,
                       SaleItemLotAllocationRepository allocationRepository, BranchRepository branchRepository,
                       CustomerRepository customerRepository, ProductRepository productRepository,
                       LotRepository lotRepository, InventoryMovementRepository movementRepository,
                       SaleChargeRepository saleChargeRepository, CommercialRuleResolver commercialRuleResolver,
                       CommercialChargeCalculationService commercialCalculationService,
                       ManualCommercialRuleService manualRuleService,
                       FinancialLedgerService financialLedgerService, AuditService auditService,
                       CurrentUser currentUser, AccessControlService accessControl, CustomerRiskService customerRiskService,
                       com.halerp.backend.settlement.application.ProducerSettlementService producerSettlementService) {
        this.saleRepository = saleRepository;
        this.itemRepository = itemRepository;
        this.allocationRepository = allocationRepository;
        this.branchRepository = branchRepository;
        this.customerRepository = customerRepository;
        this.productRepository = productRepository;
        this.lotRepository = lotRepository;
        this.movementRepository = movementRepository;
        this.saleChargeRepository = saleChargeRepository;
        this.commercialRuleResolver = commercialRuleResolver;
        this.commercialCalculationService = commercialCalculationService;
        this.manualRuleService = manualRuleService;
        this.financialLedgerService = financialLedgerService;
        this.auditService = auditService;
        this.currentUser = currentUser;
        this.accessControl = accessControl;
        this.customerRiskService=customerRiskService;
        this.producerSettlementService = producerSettlementService;
    }

    @Transactional
    public SaleResponse create(UUID branchId, CreateSaleRequest request) {
        Branch branch = branchRepository.findByIdForUpdate(branchId).or(() -> branchRepository.findById(branchId)).orElseThrow(() -> new BranchNotFoundException(branchId));
        Company company = branch.getCompany();
        Organization organization = company.getOrganization();
        validateActiveHierarchy(branch, company, organization);

        Customer customer = customerRepository.findByIdForUpdate(request.customerId())
                .orElseThrow(() -> new CustomerNotFoundException(request.customerId()));
        requireOrganization("Customer", customer.getOrganization().getId(), organization.getId());
        requireActive("Customer", customer.getId(), customer.isActive());
        customerRiskService.requireSaleAllowed(customer,request.saleDate());

        validateDistinctItems(request.items());
        Map<UUID, Product> products = loadProducts(request.items(), organization.getId(), true, false);
        List<CalculatedItem> calculatedItems = request.items().stream()
                .map(item -> calculateItem(item, products.get(item.productId())))
                .toList();
        BigDecimal subtotal = calculatedItems.stream().map(CalculatedItem::lineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP);
        ensureMoneyFits(subtotal);

        Sale sale = new Sale(organization, company, branch, customer, null, request.saleDate(),
                trimToNull(request.notes()), subtotal, subtotal);
        saleRepository.saveAndFlush(sale); // The shared database allocator assigns the reference on insert.

        List<SaleItem> items = calculatedItems.stream()
                .map(item -> new SaleItem(sale, item.product(), item.request().quantity(), item.request().unit(),
                        item.request().unitPrice(), item.lineTotal(), trimToNull(item.request().notes())))
                .toList();
        itemRepository.saveAll(items);
        manualRuleService.replaceSaleSelections(sale, request.selectedManualCommercialRuleIds());
        int manualRuleCount = normalizeIds(request.selectedManualCommercialRuleIds()).size();
        auditService.record(organization.getId(), branch.getId(), AuditEntityType.SALE, sale.getId(),
                AuditAction.CREATE, Map.of("saleNumber", sale.getSaleNumber(), "itemCount", items.size(),
                        "manualRuleCount", manualRuleCount));
        return toResponse(sale, items, Map.of(), Map.of(), manualRuleService.saleSummaries(List.of(sale)));
    }

    @Transactional
    public SaleResponse update(UUID id, UpdateSaleRequest request) {
        Sale sale = getForUpdate(id);
        branchRepository.findByIdForUpdate(sale.getBranch().getId()).orElse(sale.getBranch());
        requireSaleAccess(sale);
        if (sale.getStatus() != SaleStatus.DRAFT) {
            throw new InvalidSaleStateException(
                    "Only a DRAFT sale can be updated; current status is " + sale.getStatus());
        }
        Organization organization = sale.getOrganization();
        Company company = sale.getCompany();
        Branch branch = sale.getBranch();
        validateActiveHierarchy(branch, company, organization);

        Customer customer = customerRepository.findByIdForUpdate(request.customerId())
                .orElseThrow(() -> new CustomerNotFoundException(request.customerId()));
        requireUpdateOrganization("Customer", customer.getOrganization().getId(), organization.getId());
        requireActive("Customer", customer.getId(), customer.isActive());
        customerRiskService.requireSaleAllowed(customer,request.saleDate());
        validateDistinctItems(request.items());
        Map<UUID, Product> products = loadProducts(request.items(), organization.getId(), true, true);
        List<CalculatedItem> calculatedItems = request.items().stream()
                .map(item -> calculateItem(item, products.get(item.productId())))
                .toList();
        BigDecimal subtotal = calculatedItems.stream().map(CalculatedItem::lineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP);
        ensureMoneyFits(subtotal);

        sale.updateDraft(customer, request.saleDate(), trimToNull(request.notes()), subtotal);
        List<SaleItem> replacementItems = calculatedItems.stream()
                .map(item -> new SaleItem(sale, item.product(), item.request().quantity(), item.request().unit(),
                        item.request().unitPrice(), item.lineTotal(), trimToNull(item.request().notes())))
                .toList();
        saleRepository.saveAndFlush(sale);
        itemRepository.deleteDraftItemsBySaleId(id);
        itemRepository.saveAll(replacementItems);
        manualRuleService.replaceSaleSelections(sale, request.selectedManualCommercialRuleIds());
        int manualRuleCount = normalizeIds(request.selectedManualCommercialRuleIds()).size();
        auditService.record(organization.getId(), branch.getId(), AuditEntityType.SALE, id,
                AuditAction.UPDATE, Map.of("saleNumber", sale.getSaleNumber(),
                        "itemCount", replacementItems.size(), "manualRuleCount", manualRuleCount));
        return toResponse(sale, replacementItems, Collections.emptyMap(), Map.of(), manualRuleService.saleSummaries(List.of(sale)));
    }

    @Transactional(readOnly = true)
    public List<SaleResponse> findByBranch(UUID branchId) {
        if (!branchRepository.existsById(branchId)) throw new BranchNotFoundException(branchId);
        return loadResponses(saleRepository.findAllByBranchIdOrderBySaleDateDescCreatedAtDesc(branchId));
    }

    @Transactional(readOnly = true)
    public Page<SaleResponse> search(UUID branchId, SaleStatus status, LocalDate from, LocalDate to,
            String saleNumber, UUID customerId, int page, int size) {
        if (!branchRepository.existsById(branchId)) throw new BranchNotFoundException(branchId);
        if (from != null && to != null && from.isAfter(to)) {
            throw new InvalidDateRangeException();
        }
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100),
                Sort.by(Sort.Order.desc("saleDate"), Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
        Page<Sale> result = saleRepository.findAll(searchSpecification(
                branchId, status, from, to, trimToEmpty(saleNumber), customerId), pageable);
        return new PageImpl<>(loadResponses(result.getContent()), pageable, result.getTotalElements());
    }

    @Transactional(readOnly = true)
    public SaleResponse findById(UUID id) {
        Sale sale = saleRepository.findById(id).orElseThrow(() -> new SaleNotFoundException(id));
        return loadResponses(List.of(sale)).getFirst();
    }

    @Transactional
    public SaleResponse complete(UUID id) {
        Sale sale = getForUpdate(id);
        branchRepository.findByIdForUpdate(sale.getBranch().getId()).orElse(sale.getBranch());
        if (sale.getStatus() != SaleStatus.DRAFT) {
            throw new InvalidSaleStateException("Only a DRAFT sale can be completed; current status is " + sale.getStatus());
        }
        validateActiveHierarchy(sale.getBranch(), sale.getCompany(), sale.getOrganization());
        Customer completionCustomer=customerRepository.findByIdForUpdate(sale.getCustomer().getId()).orElseThrow(()->new CustomerNotFoundException(sale.getCustomer().getId()));
        requireOrganization("Customer", completionCustomer.getOrganization().getId(), sale.getOrganization().getId());
        requireActive("Customer", completionCustomer.getId(), completionCustomer.isActive());
        customerRiskService.requireSaleAllowed(completionCustomer,sale.getSaleDate());

        List<SaleItem> items = itemRepository.findAllBySaleIdOrderById(id);
        if (items.isEmpty()) throw new InvalidSaleStateException("A sale without items cannot be completed");
        Map<UUID, Product> products = loadProductsFromItems(items, sale.getOrganization().getId());
        BigDecimal subtotalAccumulator = BigDecimal.ZERO;
        for (SaleItem item : items) {
            BigDecimal expectedLineTotal = item.getQuantity().multiply(item.getUnitPrice())
                    .setScale(2, RoundingMode.HALF_UP);
            ensureMoneyFits(expectedLineTotal);
            if (expectedLineTotal.compareTo(item.getLineTotal()) != 0) {
                throw new InvalidSaleStateException("Sale item total does not match quantity and unit price");
            }
            subtotalAccumulator = subtotalAccumulator.add(expectedLineTotal);
        }
        BigDecimal completionSubtotal = subtotalAccumulator.setScale(2, RoundingMode.HALF_UP);
        ensureMoneyFits(completionSubtotal);
        if (completionSubtotal.compareTo(sale.getSubtotal()) != 0) {
            throw new InvalidSaleStateException("Sale subtotal does not match its persisted item totals");
        }
        if (saleChargeRepository.existsBySaleId(id)) throw new SaleCompletionConflictException();
        List<SaleCharge> commercialCharges = commercialRuleResolver.resolveForCompletion(
                        sale.getOrganization().getId(),CommercialTransactionType.SALE,sale.getSaleDate(),
                        manualRuleService.saleSelectionIds(id)).stream()
                .map(definition -> new SaleCharge(sale, definition,
                        commercialCalculationService.calculate(definition, completionSubtotal)))
                .toList();
        BigDecimal chargeTotal = CommercialChargeCalculationService.signedMoney(commercialCharges.stream()
                .map(SaleCharge::getSignedAmount).reduce(BigDecimal.ZERO, BigDecimal::add));
        BigDecimal finalTotal = CommercialChargeCalculationService.money(completionSubtotal.add(chargeTotal));
        List<SaleItem> sortedItems = items.stream()
                .sorted(Comparator.comparing(item -> item.getProduct().getId().toString()))
                .toList();

        try {
            saleChargeRepository.saveAllAndFlush(commercialCharges);
            List<SaleItemLotAllocation> allocations = new ArrayList<>();
            for (SaleItem item : sortedItems) {
                Product product = products.get(item.getProduct().getId());
                validateProductForItem(product, item.getUnit());
                allocations.addAll(allocateItem(sale, item, product));
            }
            allocationRepository.saveAllAndFlush(allocations);
            Instant occurredAt = Instant.now();
            List<InventoryMovement> movements = allocations.stream()
                    .map(allocation -> new InventoryMovement(allocation.getLot(), InventoryMovementType.SALE,
                            allocation.getQuantity().negate(), ALLOCATION_REFERENCE, allocation.getId(), occurredAt))
                    .toList();
            movementRepository.saveAll(movements);
            financialLedgerService.recordMovement(sale.getOrganization().getId(), FinancialPartyType.CUSTOMER,
                    sale.getCustomer().getId(), FinancialMovementType.CUSTOMER_SALE, finalTotal,
                    sale.getSaleDate(), "SALE", sale.getId(), "Customer sale " + sale.getSaleNumber());
            sale.complete(chargeTotal, finalTotal);
            saleRepository.saveAndFlush(sale);
            auditService.record(sale.getOrganization().getId(), sale.getBranch().getId(), AuditEntityType.SALE,
                    sale.getId(), AuditAction.COMPLETE,
                    Map.of("fromStatus", SaleStatus.DRAFT, "toStatus", SaleStatus.COMPLETED));
            return toResponse(sale, items, groupAllocations(allocations), loadChargesBySale(List.of(sale.getId())), manualRuleService.saleSummaries(List.of(sale)));
        } catch (DataIntegrityViolationException | PessimisticLockingFailureException exception) {
            throw new SaleCompletionConflictException();
        }
    }

    @Transactional
    public SaleResponse cancel(UUID id) {
        Sale sale = getForUpdate(id);
        if (sale.getStatus() == SaleStatus.CANCELLED) {
            throw new InvalidSaleStateException("Sale is already CANCELLED");
        }
        List<SaleItem> items = itemRepository.findAllBySaleIdOrderById(id);
        if (sale.getStatus() == SaleStatus.DRAFT) {
            sale.cancel();
            saleRepository.saveAndFlush(sale);
            recordCancellation(sale, SaleStatus.DRAFT);
            return toResponse(sale, items, Map.of(), loadChargesBySale(List.of(sale.getId())), manualRuleService.saleSummaries(List.of(sale)));
        }

        List<SaleItemLotAllocation> allocations = loadAllocations(items);
        if (allocations.isEmpty()) throw new SaleCancellationConflictException();
        Set<UUID> allocationIds = allocations.stream().map(SaleItemLotAllocation::getId).collect(Collectors.toSet());
        List<InventoryMovement> saleMovements = movementRepository
                .findAllByMovementTypeAndReferenceTypeAndReferenceIdIn(
                        InventoryMovementType.SALE, ALLOCATION_REFERENCE, allocationIds);
        if (saleMovements.size() != allocations.size()) throw new SaleCancellationConflictException();
        Set<UUID> movementIds = saleMovements.stream().map(InventoryMovement::getId).collect(Collectors.toSet());
        if (!movementRepository.findAllByMovementTypeAndReferenceTypeAndReferenceIdIn(
                InventoryMovementType.SALE_RETURN, REVERSAL_REFERENCE, movementIds).isEmpty()) {
            throw new SaleCancellationConflictException();
        }

        try {
            Instant occurredAt = Instant.now();
            List<InventoryMovement> reversals = saleMovements.stream()
                    .map(original -> new InventoryMovement(original.getLot(), InventoryMovementType.SALE_RETURN,
                            original.getQuantity().negate(), REVERSAL_REFERENCE, original.getId(), occurredAt))
                    .toList();
            movementRepository.saveAll(reversals);
            financialLedgerService.reverseMovement(sale.getOrganization().getId(), FinancialPartyType.CUSTOMER,
                    sale.getCustomer().getId(), FinancialMovementType.CUSTOMER_SALE,
                    FinancialMovementType.CUSTOMER_SALE_REVERSAL, "SALE", sale.getId(),
                    sale.getSaleDate(), "Customer sale cancellation " + sale.getSaleNumber());
            sale.cancel();
            saleRepository.saveAndFlush(sale);
            // Phase 5F: a settled consignment sale portion must not silently disappear or be
            // silently corrected just because the local sale is cancelled afterward - flag any
            // CONFIRMED settlement referencing these allocations for manual review instead. A DRAFT
            // settlement needs no action: its own next recalculation naturally excludes this sale,
            // since eligibility requires status=COMPLETED.
            producerSettlementService.flagForCancelledAllocations(allocationIds,
                    "Underlying sale " + sale.getSaleNumber() + " was cancelled after being included in this settlement.");
            recordCancellation(sale, SaleStatus.COMPLETED);
            return toResponse(sale, items, groupAllocations(allocations), loadChargesBySale(List.of(sale.getId())), manualRuleService.saleSummaries(List.of(sale)));
        } catch (DataIntegrityViolationException | PessimisticLockingFailureException exception) {
            throw new SaleCancellationConflictException();
        }
    }

    private void recordCancellation(Sale sale, SaleStatus fromStatus) {
        auditService.record(sale.getOrganization().getId(), sale.getBranch().getId(), AuditEntityType.SALE,
                sale.getId(), AuditAction.CANCEL,
                Map.of("fromStatus", fromStatus, "toStatus", SaleStatus.CANCELLED));
    }

    private List<SaleItemLotAllocation> allocateItem(Sale sale, SaleItem item, Product product) {
        List<Lot> lots = lotRepository.findActiveForAllocation(sale.getBranch().getId(), product.getId(), item.getUnit());
        for (Lot lot : lots) validateLotBoundary(sale, item, lot);
        Map<UUID, BigDecimal> remaining = movementRepository.summarizeRemainingByLotIds(
                        lots.stream().map(Lot::getId).toList()).stream()
                .collect(Collectors.toMap(LotRemainingProjection::getLotId, LotRemainingProjection::getRemainingQuantity));
        BigDecimal available = lots.stream().map(lot -> positive(remaining.getOrDefault(lot.getId(), ZERO_QUANTITY)))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (available.compareTo(item.getQuantity()) < 0) {
            throw new InsufficientStockException(product, item.getUnit(), item.getQuantity(), available);
        }
        BigDecimal needed = item.getQuantity();
        List<SaleItemLotAllocation> allocations = new ArrayList<>();
        for (Lot lot : lots) {
            BigDecimal lotRemaining = positive(remaining.getOrDefault(lot.getId(), ZERO_QUANTITY));
            if (lotRemaining.signum() == 0) continue;
            BigDecimal allocated = needed.min(lotRemaining);
            allocations.add(new SaleItemLotAllocation(item, lot, allocated));
            needed = needed.subtract(allocated);
            if (needed.signum() == 0) break;
        }
        if (needed.signum() != 0) throw new SaleCompletionConflictException();
        return allocations;
    }

    private List<SaleResponse> loadResponses(List<Sale> sales) {
        if (sales.isEmpty()) return List.of();
        List<SaleItem> items = itemRepository.findAllBySaleIdIn(sales.stream().map(Sale::getId).toList());
        Map<UUID, List<SaleItem>> itemsBySale = items.stream()
                .collect(Collectors.groupingBy(item -> item.getSale().getId()));
        Map<UUID, List<SaleItemLotAllocation>> allocations = groupAllocations(loadAllocations(items));
        Map<UUID, List<SaleCharge>> charges = loadChargesBySale(sales.stream().map(Sale::getId).toList());
        Map<UUID,List<com.halerp.backend.commercial.api.dto.SelectedManualCommercialRuleResponse>> selections = manualRuleService.saleSummaries(sales);
        return sales.stream().map(sale -> toResponse(sale,
                itemsBySale.getOrDefault(sale.getId(), List.of()), allocations, charges, selections)).toList();
    }

    private Map<UUID, List<SaleCharge>> loadChargesBySale(Collection<UUID> saleIds) {
        return saleChargeRepository.findAllBySaleIdInOrderByCreatedAtAscIdAsc(saleIds).stream()
                .collect(Collectors.groupingBy(charge -> charge.getSale().getId()));
    }

    private List<SaleItemLotAllocation> loadAllocations(List<SaleItem> items) {
        if (items.isEmpty()) return List.of();
        return allocationRepository.findAllBySaleItemIdIn(items.stream().map(SaleItem::getId).toList());
    }

    private static Map<UUID, List<SaleItemLotAllocation>> groupAllocations(List<SaleItemLotAllocation> allocations) {
        return allocations.stream().collect(Collectors.groupingBy(a -> a.getSaleItem().getId()));
    }

    private Map<UUID, Product> loadProducts(List<CreateSaleItemRequest> items, UUID organizationId,
                                            boolean active, boolean forbiddenBoundary) {
        Set<UUID> ids = items.stream().map(CreateSaleItemRequest::productId).collect(Collectors.toSet());
        Map<UUID, Product> products = productRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));
        for (UUID id : ids) {
            Product product = products.get(id);
            if (product == null) throw new ProductNotFoundException(id);
            if (forbiddenBoundary) {
                requireUpdateOrganization("Product", product.getOrganization().getId(), organizationId);
            } else {
                requireOrganization("Product", product.getOrganization().getId(), organizationId);
            }
            if (active) requireActive("Product", id, product.isActive());
        }
        return products;
    }

    private Map<UUID, Product> loadProductsFromItems(List<SaleItem> items, UUID organizationId) {
        List<CreateSaleItemRequest> references = items.stream()
                .map(item -> new CreateSaleItemRequest(item.getProduct().getId(), item.getQuantity(),
                        item.getUnit(), item.getUnitPrice(), item.getNotes())).toList();
        return loadProducts(references, organizationId, true, false);
    }

    private static CalculatedItem calculateItem(CreateSaleItemRequest item, Product product) {
        validateProductForItem(product, item.unit());
        BigDecimal total = item.quantity().multiply(item.unitPrice()).setScale(2, RoundingMode.HALF_UP);
        ensureMoneyFits(total);
        return new CalculatedItem(item, product, total);
    }

    private static void validateDistinctItems(List<CreateSaleItemRequest> items) {
        Set<ItemKey> keys = new HashSet<>();
        for (CreateSaleItemRequest item : items) {
            if (!keys.add(new ItemKey(item.productId(), item.unit()))) {
                throw new DuplicateSaleItemException(item.productId(), item.unit());
            }
        }
    }

    private static void validateProductForItem(Product product, UnitOfMeasure unit) {
        requireActive("Product", product.getId(), product.isActive());
        if (product.getDefaultUnit() != unit) {
            throw new SaleProductUnitMismatchException(product.getId(), product.getDefaultUnit(), unit);
        }
    }

    private static void validateActiveHierarchy(Branch branch, Company company, Organization organization) {
        requireActive("Branch", branch.getId(), branch.isActive());
        requireActive("Company", company.getId(), company.isActive());
        requireActive("Organization", organization.getId(), organization.isActive());
    }

    private static void validateLotBoundary(Sale sale, SaleItem item, Lot lot) {
        if (!lot.getOrganization().getId().equals(sale.getOrganization().getId())
                || !lot.getCompany().getId().equals(sale.getCompany().getId())
                || !lot.getBranch().getId().equals(sale.getBranch().getId())
                || !lot.getProduct().getId().equals(item.getProduct().getId())) {
            throw new SaleTenantBoundaryViolationException("Allocated lot does not belong to the sale stock scope");
        }
    }

    private Sale getForUpdate(UUID id) {
        return saleRepository.findByIdForUpdate(id).orElseThrow(() -> new SaleNotFoundException(id));
    }

    private void requireSaleAccess(Sale sale) {
        if (!sale.getOrganization().getId().equals(currentUser.organizationId())
                || !accessControl.branch(sale.getBranch().getId())) {
            throw new AccessDeniedException("Access denied");
        }
    }

    private static void requireOrganization(String type, UUID actual, UUID expected) {
        if (!actual.equals(expected)) throw new SaleTenantBoundaryViolationException(type + " belongs to another organization");
    }
    private static void requireUpdateOrganization(String type, UUID actual, UUID expected) {
        if (!actual.equals(expected)) throw new AccessDeniedException(type + " belongs to another organization");
    }
    private static void requireActive(String type, UUID id, boolean active) {
        if (!active) throw new InactiveSaleMasterDataException(type, id);
    }
    private static BigDecimal positive(BigDecimal value) { return value.signum() > 0 ? value : ZERO_QUANTITY; }
    private static void ensureMoneyFits(BigDecimal amount) {
        if (amount.precision() - amount.scale() > 17) throw new InvalidSaleAmountException();
    }
    private static String trimToNull(String value) { return value == null || value.isBlank() ? null : value.trim(); }
    private static String trimToEmpty(String value) { return value == null ? "" : value.trim(); }

    private static Specification<Sale> searchSpecification(UUID branchId, SaleStatus status,
            LocalDate from, LocalDate to, String saleNumber, UUID customerId) {
        return (root, query, builder) -> {
            List<jakarta.persistence.criteria.Predicate> predicates = new ArrayList<>();
            predicates.add(builder.equal(root.get("branch").get("id"), branchId));
            if (status != null) predicates.add(builder.equal(root.get("status"), status));
            if (from != null) predicates.add(builder.greaterThanOrEqualTo(root.get("saleDate"), from));
            if (to != null) predicates.add(builder.lessThanOrEqualTo(root.get("saleDate"), to));
            if (!saleNumber.isBlank()) {
                predicates.add(builder.like(builder.lower(root.get("saleNumber")),
                        builder.lower(builder.literal("%" + saleNumber + "%"))));
            }
            if (customerId != null) predicates.add(builder.equal(root.get("customer").get("id"), customerId));
            return builder.and(predicates.toArray(jakarta.persistence.criteria.Predicate[]::new));
        };
    }

    private static SaleResponse toResponse(Sale sale, List<SaleItem> items,
                                           Map<UUID, List<SaleItemLotAllocation>> allocations,
                                           Map<UUID, List<SaleCharge>> charges,
                                           Map<UUID,List<com.halerp.backend.commercial.api.dto.SelectedManualCommercialRuleResponse>> selections) {
        List<SaleItemResponse> itemResponses = items.stream().map(item -> new SaleItemResponse(
                item.getId(), item.getProduct().getId(), item.getQuantity(), item.getUnit(), item.getUnitPrice(),
                item.getLineTotal(), item.getNotes(), allocations.getOrDefault(item.getId(), List.of()).stream()
                .map(a -> new SaleAllocationResponse(a.getId(), a.getLot().getId(), a.getLot().getLotNumber(), a.getQuantity()))
                .toList())).toList();
        List<SaleChargeResponse> chargeResponses = charges.getOrDefault(sale.getId(), List.of()).stream()
                .map(charge -> new SaleChargeResponse(charge.getId(),
                        charge.getChargeDefinition() == null ? null : charge.getChargeDefinition().getId(),
                        charge.getChargeCode(), charge.getChargeName(), charge.getChargeType(),
                        charge.getCalculationType(), charge.getTransactionType(), charge.getEffect(),
                        charge.getBaseType(), charge.getRate(), charge.getFixedAmount(),
                        charge.getBaseAmount(), charge.getAmount(), charge.getSignedAmount(), charge.getCreatedAt()))
                .toList();
        return new SaleResponse(sale.getId(), sale.getOrganization().getId(), sale.getCompany().getId(),
                sale.getBranch().getId(), sale.getCustomer().getId(), sale.getSaleNumber(), sale.getSaleDate(),
                sale.getStatus(), sale.getNotes(), sale.getSubtotal(), sale.getChargeTotal(), sale.getTotalAmount(),
                sale.getCreatedAt(), sale.getUpdatedAt(), itemResponses, chargeResponses,
                selections.getOrDefault(sale.getId(),List.of()));
    }
    private static Set<UUID> normalizeIds(Collection<UUID> ids){return ids==null?Set.of():new HashSet<>(ids);}

    private record ItemKey(UUID productId, UnitOfMeasure unit) {}
    private record CalculatedItem(CreateSaleItemRequest request, Product product, BigDecimal lineTotal) {}
}
