package com.halerp.backend.receiving.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.AuditAction;
import com.halerp.backend.audit.domain.AuditEntityType;
import com.halerp.backend.commercial.api.dto.GoodsReceiptChargeResponse;
import com.halerp.backend.commercial.application.*;
import com.halerp.backend.commercial.domain.*;
import com.halerp.backend.commercial.persistence.GoodsReceiptChargeRepository;
import com.halerp.backend.financial.application.FinancialLedgerService;
import com.halerp.backend.financial.application.MissingPurchaseCostException;
import com.halerp.backend.financial.domain.FinancialMovementType;
import com.halerp.backend.financial.domain.FinancialPartyType;
import com.halerp.backend.inventory.domain.InventoryMovement;
import com.halerp.backend.inventory.domain.InventoryMovementType;
import com.halerp.backend.inventory.domain.Lot;
import com.halerp.backend.inventory.persistence.InventoryMovementRepository;
import com.halerp.backend.inventory.persistence.LotNumberRepository;
import com.halerp.backend.inventory.persistence.LotRepository;
import com.halerp.backend.inventory.persistence.LotRemainingProjection;
import com.halerp.backend.organization.application.BranchNotFoundException;
import com.halerp.backend.organization.domain.Branch;
import com.halerp.backend.organization.domain.Company;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.organization.persistence.BranchRepository;
import com.halerp.backend.producer.application.ProducerNotFoundException;
import com.halerp.backend.producer.domain.Producer;
import com.halerp.backend.producer.persistence.ProducerRepository;
import com.halerp.backend.product.application.ProductNotFoundException;
import com.halerp.backend.product.domain.Product;
import com.halerp.backend.product.persistence.ProductRepository;
import com.halerp.backend.receiving.api.dto.*;
import com.halerp.backend.receiving.domain.*;
import com.halerp.backend.receiving.persistence.GoodsReceiptItemRepository;
import com.halerp.backend.receiving.persistence.GoodsReceiptRepository;
import com.halerp.backend.shared.application.InvalidDateRangeException;
import com.halerp.backend.shared.security.CurrentUser;
import com.halerp.backend.shared.security.AccessControlService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.domain.Specification;

import java.time.Instant;
import java.time.LocalDate;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class GoodsReceiptService {
    private static final String GOODS_RECEIPT_ITEM_REFERENCE = "GOODS_RECEIPT_ITEM";
    private static final String INVENTORY_MOVEMENT_REFERENCE = "INVENTORY_MOVEMENT";

    private final GoodsReceiptRepository receiptRepository;
    private final GoodsReceiptItemRepository itemRepository;
    private final BranchRepository branchRepository;
    private final ProducerRepository producerRepository;
    private final ProductRepository productRepository;
    private final LotRepository lotRepository;
    private final LotNumberRepository lotNumberRepository;
    private final InventoryMovementRepository movementRepository;
    private final GoodsReceiptChargeRepository chargeRepository;
    private final CommercialRuleResolver commercialRuleResolver;
    private final CommercialChargeCalculationService commercialCalculationService;
    private final ManualCommercialRuleService manualRuleService;
    private final FinancialLedgerService financialLedgerService;
    private final AuditService auditService;
    private final CurrentUser currentUser;
    private final AccessControlService accessControl;

    public GoodsReceiptService(GoodsReceiptRepository receiptRepository,
                               GoodsReceiptItemRepository itemRepository,
                               BranchRepository branchRepository,
                               ProducerRepository producerRepository,
                               ProductRepository productRepository,
                               LotRepository lotRepository,
                               LotNumberRepository lotNumberRepository,
                               InventoryMovementRepository movementRepository,
                               GoodsReceiptChargeRepository chargeRepository,
                               CommercialRuleResolver commercialRuleResolver,
                               CommercialChargeCalculationService commercialCalculationService,
                               ManualCommercialRuleService manualRuleService,
                               FinancialLedgerService financialLedgerService,
                               AuditService auditService,
                               CurrentUser currentUser,
                               AccessControlService accessControl) {
        this.receiptRepository = receiptRepository;
        this.itemRepository = itemRepository;
        this.branchRepository = branchRepository;
        this.producerRepository = producerRepository;
        this.productRepository = productRepository;
        this.lotRepository = lotRepository;
        this.lotNumberRepository = lotNumberRepository;
        this.movementRepository = movementRepository;
        this.chargeRepository = chargeRepository;
        this.commercialRuleResolver = commercialRuleResolver;
        this.commercialCalculationService = commercialCalculationService;
        this.manualRuleService = manualRuleService;
        this.financialLedgerService = financialLedgerService;
        this.auditService = auditService;
        this.currentUser = currentUser;
        this.accessControl = accessControl;
    }

    @Transactional
    public GoodsReceiptResponse create(UUID branchId, CreateGoodsReceiptRequest request) {
        Branch branch = branchRepository.findByIdForUpdate(branchId).or(() -> branchRepository.findById(branchId))
                .orElseThrow(() -> new BranchNotFoundException(branchId));
        Company company = branch.getCompany();
        Organization organization = company.getOrganization();
        UUID organizationId = organization.getId();
        requireActive("Branch", branch.getId(), branch.isActive());
        requireActive("Company", company.getId(), company.isActive());
        requireActive("Organization", organizationId, organization.isActive());

        Producer producer = producerRepository.findById(request.producerId())
                .orElseThrow(() -> new ProducerNotFoundException(request.producerId()));
        requireSameOrganization("Producer", producer.getOrganization().getId(), organizationId);
        requireActive("Producer", producer.getId(), producer.isActive());

        validateDistinctItems(request.items());
        Map<UUID, Product> products = loadAndValidateProducts(request.items(), organizationId);
        validateItems(request.items(), products);
        String receiptNumber = normalizeReceiptNumber(request.receiptNumber());
        if (receiptRepository.existsByBranchIdAndReceiptNumber(branchId, receiptNumber)) {
            throw new DuplicateReceiptNumberException(branchId, receiptNumber);
        }

        GoodsReceipt receipt = new GoodsReceipt(organization, company, branch, producer,
                receiptNumber, request.receiptDate(), trimToNull(request.notes()));
        try {
            receiptRepository.saveAndFlush(receipt);
        } catch (DataIntegrityViolationException exception) {
            throw new DuplicateReceiptNumberException(branchId, receiptNumber);
        }

        List<GoodsReceiptItem> items = request.items().stream()
                .map(item -> new GoodsReceiptItem(receipt, products.get(item.productId()), item.quantity(), item.unit(),
                        item.unitWeightKg(), item.grossWeightKg(), item.tareWeightKg(), item.netWeightKg(),
                        item.unitCost(), trimToNull(item.notes())))
                .toList();
        itemRepository.saveAll(items);
        manualRuleService.replaceReceiptSelections(receipt,request.selectedManualCommercialRuleIds());
        int manualRuleCount=normalizeIds(request.selectedManualCommercialRuleIds()).size();
        auditService.record(organizationId, branchId, AuditEntityType.GOODS_RECEIPT, receipt.getId(),
                AuditAction.CREATE,
                Map.of("receiptNumber", receipt.getReceiptNumber(), "itemCount", items.size(),"manualRuleCount",manualRuleCount));
        return toResponse(receipt, items, Map.of(),manualRuleService.receiptSummaries(List.of(receipt)));
    }

    @Transactional
    public GoodsReceiptResponse update(UUID id, UpdateGoodsReceiptRequest request) {
        GoodsReceipt receipt = getForUpdate(id);
        branchRepository.findByIdForUpdate(receipt.getBranch().getId()).orElse(receipt.getBranch());
        if (!receipt.getOrganization().getId().equals(currentUser.organizationId())) {
            throw new AccessDeniedException("Access denied");
        }
        if (!accessControl.branch(receipt.getBranch().getId())) throw new AccessDeniedException("Access denied");
        if (receipt.getStatus() != GoodsReceiptStatus.DRAFT) {
            throw new InvalidGoodsReceiptStateException(
                    "Only a DRAFT goods receipt can be updated; current status is " + receipt.getStatus());
        }
        Organization organization = receipt.getOrganization();
        Company company = receipt.getCompany();
        Branch branch = receipt.getBranch();
        requireActive("Branch", branch.getId(), branch.isActive());
        requireActive("Company", company.getId(), company.isActive());
        requireActive("Organization", organization.getId(), organization.isActive());

        Producer producer = producerRepository.findById(request.producerId())
                .orElseThrow(() -> new ProducerNotFoundException(request.producerId()));
        requireSameOrganization("Producer", producer.getOrganization().getId(), organization.getId());
        requireActive("Producer", producer.getId(), producer.isActive());
        validateDistinctItems(request.items());
        Map<UUID, Product> products = loadAndValidateProducts(request.items(), organization.getId());
        validateItems(request.items(), products);

        String receiptNumber = normalizeReceiptNumber(request.receiptNumber());
        if (receiptRepository.existsByBranchIdAndReceiptNumberAndIdNot(branch.getId(), receiptNumber, id)) {
            throw new DuplicateReceiptNumberException(branch.getId(), receiptNumber);
        }
        receipt.updateDraft(producer, receiptNumber, request.receiptDate(), trimToNull(request.notes()));
        List<GoodsReceiptItem> replacementItems = request.items().stream()
                .map(item -> new GoodsReceiptItem(receipt, products.get(item.productId()), item.quantity(), item.unit(),
                        item.unitWeightKg(), item.grossWeightKg(), item.tareWeightKg(), item.netWeightKg(),
                        item.unitCost(), trimToNull(item.notes())))
                .toList();
        try {
            receiptRepository.saveAndFlush(receipt);
        } catch (DataIntegrityViolationException exception) {
            throw new DuplicateReceiptNumberException(branch.getId(), receiptNumber);
        }
        itemRepository.deleteDraftItemsByReceiptId(id);
        itemRepository.saveAll(replacementItems);
        manualRuleService.replaceReceiptSelections(receipt,request.selectedManualCommercialRuleIds());
        int manualRuleCount=normalizeIds(request.selectedManualCommercialRuleIds()).size();
        auditService.record(organization.getId(), branch.getId(), AuditEntityType.GOODS_RECEIPT, id,
                AuditAction.UPDATE,
                Map.of("receiptNumber", receipt.getReceiptNumber(), "itemCount", replacementItems.size(),"manualRuleCount",manualRuleCount));
        return toResponse(receipt, replacementItems, Map.of(),manualRuleService.receiptSummaries(List.of(receipt)));
    }

    @Transactional(readOnly = true)
    public List<GoodsReceiptResponse> findByBranch(UUID branchId) {
        if (!branchRepository.existsById(branchId)) throw new BranchNotFoundException(branchId);
        List<GoodsReceipt> receipts = receiptRepository.findAllByBranchIdOrderByReceiptDateDescCreatedAtDesc(branchId);
        return loadResponses(receipts);
    }

    private List<GoodsReceiptResponse> loadResponses(List<GoodsReceipt> receipts) {
        if (receipts.isEmpty()) return List.of();
        List<GoodsReceiptItem> items = itemRepository.findAllByGoodsReceiptIdIn(
                receipts.stream().map(GoodsReceipt::getId).toList());
        Map<UUID, List<GoodsReceiptItem>> itemsByReceipt = items.stream()
                .collect(Collectors.groupingBy(item -> item.getGoodsReceipt().getId()));
        Map<UUID, List<GoodsReceiptCharge>> chargesByReceipt = loadChargesByReceipt(
                receipts.stream().map(GoodsReceipt::getId).toList());
        Map<UUID,List<com.halerp.backend.commercial.api.dto.SelectedManualCommercialRuleResponse>> selections=manualRuleService.receiptSummaries(receipts);
        return receipts.stream()
                .map(receipt -> toResponse(receipt, itemsByReceipt.getOrDefault(receipt.getId(), List.of()),
                        chargesByReceipt,selections))
                .toList();
    }

    @Transactional(readOnly = true)
    public Page<GoodsReceiptResponse> search(UUID branchId, GoodsReceiptStatus status, java.time.LocalDate from,
            java.time.LocalDate to, String receiptNumber, UUID producerId, int page, int size) {
        if (!branchRepository.existsById(branchId)) throw new BranchNotFoundException(branchId);
        if (from != null && to != null && from.isAfter(to)) {
            throw new InvalidDateRangeException();
        }
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100),
                Sort.by(Sort.Order.desc("receiptDate"), Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
        Page<GoodsReceipt> result = receiptRepository.findAll(searchSpecification(
                branchId, status, from, to, trimToEmpty(receiptNumber), producerId), pageable);
        return new PageImpl<>(loadResponses(result.getContent()), pageable, result.getTotalElements());
    }

    @Transactional(readOnly = true)
    public GoodsReceiptResponse findById(UUID id) {
        GoodsReceipt receipt = receiptRepository.findById(id)
                .orElseThrow(() -> new GoodsReceiptNotFoundException(id));
        return toResponse(receipt, itemRepository.findAllByGoodsReceiptIdOrderById(id),
                loadChargesByReceipt(List.of(id)),manualRuleService.receiptSummaries(List.of(receipt)));
    }

    @Transactional
    public GoodsReceiptResponse complete(UUID id) {
        GoodsReceipt receipt = getForUpdate(id);
        branchRepository.findByIdForUpdate(receipt.getBranch().getId()).orElse(receipt.getBranch());
        if (receipt.getStatus() != GoodsReceiptStatus.DRAFT) {
            throw new InvalidGoodsReceiptStateException(
                    "Only a DRAFT goods receipt can be completed; current status is " + receipt.getStatus());
        }
        requireActive("Branch", receipt.getBranch().getId(), receipt.getBranch().isActive());
        requireActive("Company", receipt.getCompany().getId(), receipt.getCompany().isActive());
        requireActive("Organization", receipt.getOrganization().getId(), receipt.getOrganization().isActive());
        requireSameOrganization("Producer", receipt.getProducer().getOrganization().getId(),
                receipt.getOrganization().getId());
        requireActive("Producer", receipt.getProducer().getId(), receipt.getProducer().isActive());
        List<GoodsReceiptItem> items = itemRepository.findAllByGoodsReceiptIdOrderById(id);
        if (items.isEmpty()) {
            throw new InvalidGoodsReceiptStateException("A goods receipt without items cannot be completed");
        }
        for (GoodsReceiptItem item : items) {
            requireSameOrganization("Product", item.getProduct().getOrganization().getId(),
                    receipt.getOrganization().getId());
            requireActive("Product", item.getProduct().getId(), item.getProduct().isActive());
            if (item.getProduct().getDefaultUnit() != item.getUnit()) {
                throw new ProductUnitMismatchException(
                        item.getProduct().getId(), item.getProduct().getDefaultUnit(), item.getUnit());
            }
        }
        BigDecimal purchaseSubtotal = calculatePurchaseTotal(items);
        if (chargeRepository.existsByGoodsReceiptId(id)) throw new ReceiptCompletionConflictException();
        List<GoodsReceiptCharge> commercialCharges = commercialRuleResolver.resolveForCompletion(
                        receipt.getOrganization().getId(),CommercialTransactionType.GOODS_RECEIPT,receipt.getReceiptDate(),
                        manualRuleService.receiptSelectionIds(id)).stream()
                .map(definition -> new GoodsReceiptCharge(receipt, definition,
                        commercialCalculationService.calculate(definition, purchaseSubtotal)))
                .toList();
        BigDecimal chargeTotal = CommercialChargeCalculationService.signedMoney(commercialCharges.stream()
                .map(GoodsReceiptCharge::getSignedAmount).reduce(BigDecimal.ZERO, BigDecimal::add));
        BigDecimal producerPayableAmount = CommercialChargeCalculationService.money(
                purchaseSubtotal.add(chargeTotal));

        try {
            chargeRepository.saveAllAndFlush(commercialCharges);
            Instant occurredAt = Instant.now();
            List<Lot> lots = items.stream()
                    .map(item -> new Lot(receipt, item, generateLotNumber(receipt), occurredAt))
                    .toList();
            lots = lotRepository.saveAllAndFlush(lots);

            List<InventoryMovement> movements = lots.stream()
                    .map(lot -> new InventoryMovement(lot, InventoryMovementType.GOODS_RECEIPT,
                            lot.getReceivedQuantity(), GOODS_RECEIPT_ITEM_REFERENCE,
                            lot.getGoodsReceiptItem().getId(), occurredAt))
                    .toList();
            movementRepository.saveAll(movements);
            financialLedgerService.recordMovement(receipt.getOrganization().getId(), FinancialPartyType.PRODUCER,
                    receipt.getProducer().getId(), FinancialMovementType.PRODUCER_PURCHASE, producerPayableAmount,
                    receipt.getReceiptDate(), "GOODS_RECEIPT", receipt.getId(),
                    "Producer purchase " + receipt.getReceiptNumber());
            receipt.complete(purchaseSubtotal, chargeTotal, producerPayableAmount);
            receiptRepository.saveAndFlush(receipt);
            auditService.record(receipt.getOrganization().getId(), receipt.getBranch().getId(),
                    AuditEntityType.GOODS_RECEIPT, receipt.getId(), AuditAction.COMPLETE,
                    Map.of("fromStatus", GoodsReceiptStatus.DRAFT, "toStatus", GoodsReceiptStatus.COMPLETED));
            return toResponse(receipt, items, loadChargesByReceipt(List.of(receipt.getId())),manualRuleService.receiptSummaries(List.of(receipt)));
        } catch (DataIntegrityViolationException exception) {
            throw new ReceiptCompletionConflictException();
        }
    }

    @Transactional
    public GoodsReceiptResponse reverse(UUID id) {
        GoodsReceipt receipt = getForUpdate(id);
        requireReceiptAccess(receipt);
        if (receipt.getStatus() != GoodsReceiptStatus.COMPLETED) {
            throw new InvalidGoodsReceiptStateException(
                    "Only a COMPLETED goods receipt can be reversed; current status is " + receipt.getStatus());
        }
        List<GoodsReceiptItem> items = itemRepository.findAllByGoodsReceiptIdOrderById(id);
        List<Lot> lots = lotRepository.findAllByGoodsReceiptIdForReversal(id);
        if (items.isEmpty() || lots.size() != items.size()) throw new GoodsReceiptReversalConflictException();

        List<UUID> lotIds = lots.stream().map(Lot::getId).toList();
        if (lots.stream().anyMatch(lot -> !lot.isActive())
                || movementRepository.existsByLotIdInAndMovementTypeNot(
                        lotIds, InventoryMovementType.GOODS_RECEIPT)) {
            throw new GoodsReceiptReversalConflictException();
        }
        Map<UUID, BigDecimal> remainingByLot = movementRepository.summarizeRemainingByLotIds(lotIds).stream()
                .collect(Collectors.toMap(LotRemainingProjection::getLotId,
                        LotRemainingProjection::getRemainingQuantity));
        if (lots.stream().anyMatch(lot -> lot.getReceivedQuantity().compareTo(
                remainingByLot.getOrDefault(lot.getId(), BigDecimal.ZERO)) != 0)) {
            throw new GoodsReceiptReversalConflictException();
        }

        Set<UUID> itemIds = items.stream().map(GoodsReceiptItem::getId).collect(Collectors.toSet());
        List<InventoryMovement> originals = movementRepository
                .findAllByMovementTypeAndReferenceTypeAndReferenceIdIn(
                        InventoryMovementType.GOODS_RECEIPT, GOODS_RECEIPT_ITEM_REFERENCE, itemIds);
        Map<UUID, InventoryMovement> originalByLot = originals.stream().collect(Collectors.toMap(
                movement -> movement.getLot().getId(), Function.identity(), (left, right) -> {
                    throw new GoodsReceiptReversalConflictException();
                }));
        if (originals.size() != lots.size() || lots.stream().anyMatch(lot -> {
            InventoryMovement movement = originalByLot.get(lot.getId());
            return movement == null || movement.getQuantity().compareTo(lot.getReceivedQuantity()) != 0
                    || !lot.getGoodsReceiptItem().getId().equals(movement.getReferenceId());
        })) throw new GoodsReceiptReversalConflictException();

        try {
            Instant occurredAt = Instant.now();
            List<InventoryMovement> reversals = lots.stream().map(lot -> {
                InventoryMovement original = originalByLot.get(lot.getId());
                return new InventoryMovement(lot, InventoryMovementType.GOODS_RECEIPT_REVERSAL,
                        original.getQuantity().negate(), INVENTORY_MOVEMENT_REFERENCE,
                        original.getId(), occurredAt);
            }).toList();
            movementRepository.saveAllAndFlush(reversals);
            lots.forEach(Lot::deactivate);
            lotRepository.saveAllAndFlush(lots);
            financialLedgerService.reverseMovement(receipt.getOrganization().getId(), FinancialPartyType.PRODUCER,
                    receipt.getProducer().getId(), FinancialMovementType.PRODUCER_PURCHASE,
                    FinancialMovementType.PRODUCER_PURCHASE_REVERSAL, "GOODS_RECEIPT", receipt.getId(),
                    receipt.getReceiptDate(), "Producer purchase reversal " + receipt.getReceiptNumber());
            receipt.reverse();
            receiptRepository.saveAndFlush(receipt);
            auditService.record(receipt.getOrganization().getId(), receipt.getBranch().getId(),
                    AuditEntityType.GOODS_RECEIPT, receipt.getId(), AuditAction.REVERSE,
                    Map.of("fromStatus", GoodsReceiptStatus.COMPLETED, "toStatus", GoodsReceiptStatus.REVERSED,
                            "receiptNumber", receipt.getReceiptNumber(), "itemCount", items.size()));
            return toResponse(receipt, items, loadChargesByReceipt(List.of(id)),manualRuleService.receiptSummaries(List.of(receipt)));
        } catch (DataIntegrityViolationException | PessimisticLockingFailureException exception) {
            throw new GoodsReceiptReversalConflictException();
        }
    }

    @Transactional
    public GoodsReceiptResponse cancel(UUID id) {
        GoodsReceipt receipt = getForUpdate(id);
        if (receipt.getStatus() == GoodsReceiptStatus.COMPLETED) {
            throw new InvalidGoodsReceiptStateException(
                    "A COMPLETED goods receipt requires inventory reversal and cannot be cancelled yet");
        }
        if (receipt.getStatus() == GoodsReceiptStatus.CANCELLED) {
            throw new InvalidGoodsReceiptStateException("Goods receipt is already CANCELLED");
        }
        receipt.cancel();
        receiptRepository.saveAndFlush(receipt);
        auditService.record(receipt.getOrganization().getId(), receipt.getBranch().getId(),
                AuditEntityType.GOODS_RECEIPT, receipt.getId(), AuditAction.CANCEL,
                Map.of("fromStatus", GoodsReceiptStatus.DRAFT, "toStatus", GoodsReceiptStatus.CANCELLED));
        return toResponse(receipt, itemRepository.findAllByGoodsReceiptIdOrderById(id),
                loadChargesByReceipt(List.of(id)),manualRuleService.receiptSummaries(List.of(receipt)));
    }

    private GoodsReceipt getForUpdate(UUID id) {
        return receiptRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new GoodsReceiptNotFoundException(id));
    }

    private void requireReceiptAccess(GoodsReceipt receipt) {
        if (!receipt.getOrganization().getId().equals(currentUser.organizationId())
                || !accessControl.branch(receipt.getBranch().getId())) {
            throw new AccessDeniedException("Access denied");
        }
    }

    private Map<UUID, Product> loadAndValidateProducts(List<CreateGoodsReceiptItemRequest> items,
                                                       UUID organizationId) {
        Set<UUID> productIds = items.stream()
                .map(CreateGoodsReceiptItemRequest::productId).collect(Collectors.toSet());
        Map<UUID, Product> products = productRepository.findAllById(productIds).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));
        for (UUID productId : productIds) {
            Product product = products.get(productId);
            if (product == null) throw new ProductNotFoundException(productId);
            requireSameOrganization("Product", product.getOrganization().getId(), organizationId);
            requireActive("Product", product.getId(), product.isActive());
        }
        return products;
    }

    private static void validateDistinctItems(List<CreateGoodsReceiptItemRequest> items) {
        Set<ReceiptItemKey> keys = new HashSet<>();
        for (CreateGoodsReceiptItemRequest item : items) {
            ReceiptItemKey key = new ReceiptItemKey(item.productId(), item.unit());
            if (!keys.add(key)) throw new DuplicateReceiptItemException(item.productId(), item.unit());
        }
    }

    private static void validateItems(List<CreateGoodsReceiptItemRequest> items, Map<UUID, Product> products) {
        for (CreateGoodsReceiptItemRequest item : items) {
            Product product = products.get(item.productId());
            if (product.getDefaultUnit() != item.unit()) {
                throw new ProductUnitMismatchException(product.getId(), product.getDefaultUnit(), item.unit());
            }
            validateWeights(item);
        }
    }

    private static void validateWeights(CreateGoodsReceiptItemRequest item) {
        if (item.grossWeightKg() == null || item.tareWeightKg() == null) return;
        if (item.tareWeightKg().compareTo(item.grossWeightKg()) > 0) {
            throw new InvalidWeightException("Tare weight must not exceed gross weight");
        }
        if (item.netWeightKg() != null) {
            var expectedNet = item.grossWeightKg().subtract(item.tareWeightKg());
            if (item.netWeightKg().compareTo(expectedNet) != 0) {
                throw new InvalidWeightException("Net weight must equal gross weight minus tare weight");
            }
        }
    }

    private static BigDecimal calculatePurchaseTotal(List<GoodsReceiptItem> items) {
        BigDecimal total = BigDecimal.ZERO;
        for (GoodsReceiptItem item : items) {
            if (item.getUnitCost() == null) throw new MissingPurchaseCostException(item.getId());
            BigDecimal lineTotal = item.getQuantity().multiply(item.getUnitCost())
                    .setScale(2, RoundingMode.HALF_UP);
            total = total.add(lineTotal);
        }
        return FinancialLedgerService.normalizeAmount(total);
    }

    private static void requireSameOrganization(String resource, UUID actual, UUID expected) {
        if (!actual.equals(expected)) {
            throw new TenantBoundaryViolationException(resource + " does not belong to the receipt organization");
        }
    }

    private static void requireActive(String resourceType, UUID id, boolean active) {
        if (!active) throw new InactiveMasterDataException(resourceType, id);
    }

    private String generateLotNumber(GoodsReceipt receipt) {
        return String.format(Locale.ROOT, "%04d-%s-%06d", receipt.getReceiptDate().getYear(),
                receipt.getBranch().getCode().trim().toUpperCase(Locale.ROOT), lotNumberRepository.nextValue());
    }

    private static String normalizeReceiptNumber(String receiptNumber) {
        return receiptNumber.trim().toUpperCase(Locale.ROOT);
    }

    private Map<UUID, List<GoodsReceiptCharge>> loadChargesByReceipt(Collection<UUID> receiptIds) {
        return chargeRepository.findAllByGoodsReceiptIdInOrderByCreatedAtAscIdAsc(receiptIds).stream()
                .collect(Collectors.groupingBy(charge -> charge.getGoodsReceipt().getId()));
    }

    private static GoodsReceiptResponse toResponse(GoodsReceipt receipt, List<GoodsReceiptItem> items,
                                                    Map<UUID, List<GoodsReceiptCharge>> charges,
                                                    Map<UUID,List<com.halerp.backend.commercial.api.dto.SelectedManualCommercialRuleResponse>> selections) {
        List<GoodsReceiptChargeResponse> chargeResponses = charges.getOrDefault(receipt.getId(), List.of()).stream()
                .map(charge -> new GoodsReceiptChargeResponse(charge.getId(),
                        charge.getChargeDefinition() == null ? null : charge.getChargeDefinition().getId(),
                        charge.getChargeCode(), charge.getChargeName(), charge.getChargeType(),
                        charge.getCalculationType(), charge.getTransactionType(), charge.getEffect(),
                        charge.getBaseType(), charge.getRate(), charge.getFixedAmount(), charge.getBaseAmount(),
                        charge.getAmount(), charge.getSignedAmount(), charge.getCreatedAt()))
                .toList();
        return new GoodsReceiptResponse(receipt.getId(), receipt.getOrganization().getId(),
                receipt.getCompany().getId(), receipt.getBranch().getId(), receipt.getProducer().getId(),
                receipt.getReceiptNumber(), receipt.getReceiptDate(), receipt.getStatus(), receipt.getNotes(),
                receipt.getPurchaseSubtotal(), receipt.getChargeTotal(), receipt.getProducerPayableAmount(),
                receipt.getCreatedAt(), receipt.getUpdatedAt(),
                items.stream().map(GoodsReceiptService::toItemResponse).toList(), chargeResponses,
                selections.getOrDefault(receipt.getId(),List.of()));
    }

    private static GoodsReceiptItemResponse toItemResponse(GoodsReceiptItem item) {
        return new GoodsReceiptItemResponse(item.getId(), item.getProduct().getId(), item.getQuantity(), item.getUnit(),
                item.getUnitWeightKg(), item.getGrossWeightKg(), item.getTareWeightKg(), item.getNetWeightKg(),
                item.getUnitCost(), item.getNotes());
    }

    private static String trimToNull(String value) { return value == null || value.isBlank() ? null : value.trim(); }
    private static String trimToEmpty(String value) { return value == null ? "" : value.trim(); }

    private static Specification<GoodsReceipt> searchSpecification(UUID branchId, GoodsReceiptStatus status,
            LocalDate from, LocalDate to, String receiptNumber, UUID producerId) {
        return (root, query, builder) -> {
            List<jakarta.persistence.criteria.Predicate> predicates = new ArrayList<>();
            predicates.add(builder.equal(root.get("branch").get("id"), branchId));
            if (status != null) predicates.add(builder.equal(root.get("status"), status));
            if (from != null) predicates.add(builder.greaterThanOrEqualTo(root.get("receiptDate"), from));
            if (to != null) predicates.add(builder.lessThanOrEqualTo(root.get("receiptDate"), to));
            if (!receiptNumber.isBlank()) {
                predicates.add(builder.like(builder.lower(root.get("receiptNumber")),
                        builder.lower(builder.literal("%" + receiptNumber + "%"))));
            }
            if (producerId != null) predicates.add(builder.equal(root.get("producer").get("id"), producerId));
            return builder.and(predicates.toArray(jakarta.persistence.criteria.Predicate[]::new));
        };
    }
    private static Set<UUID> normalizeIds(Collection<UUID> ids){return ids==null?Set.of():new HashSet<>(ids);}

    private record ReceiptItemKey(UUID productId, com.halerp.backend.shared.domain.UnitOfMeasure unit) {}
}
