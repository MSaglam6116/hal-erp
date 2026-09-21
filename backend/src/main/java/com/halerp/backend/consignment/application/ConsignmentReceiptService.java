package com.halerp.backend.consignment.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.AuditAction;
import com.halerp.backend.audit.domain.AuditEntityType;
import com.halerp.backend.consignment.api.dto.*;
import com.halerp.backend.consignment.domain.*;
import com.halerp.backend.consignment.persistence.*;
import com.halerp.backend.inventory.domain.*;
import com.halerp.backend.inventory.persistence.*;
import com.halerp.backend.organization.application.BranchNotFoundException;
import com.halerp.backend.organization.domain.*;
import com.halerp.backend.organization.persistence.BranchRepository;
import com.halerp.backend.producer.application.ProducerNotFoundException;
import com.halerp.backend.producer.domain.Producer;
import com.halerp.backend.producer.persistence.ProducerRepository;
import com.halerp.backend.product.application.ProductNotFoundException;
import com.halerp.backend.product.domain.Product;
import com.halerp.backend.product.persistence.ProductRepository;
import com.halerp.backend.receiving.application.*;
import com.halerp.backend.shared.application.InvalidDateRangeException;
import com.halerp.backend.shared.security.AccessControlService;
import com.halerp.backend.shared.security.CurrentUser;
import com.halerp.backend.user.domain.AppUser;
import jakarta.persistence.EntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ConsignmentReceiptService {
    private static final String ITEM_REFERENCE = "CONSIGNMENT_RECEIPT_ITEM";
    private static final String MOVEMENT_REFERENCE = "INVENTORY_MOVEMENT";

    private final ConsignmentReceiptRepository receiptRepository;
    private final ConsignmentReceiptItemRepository itemRepository;
    private final BranchRepository branchRepository;
    private final ProducerRepository producerRepository;
    private final ProductRepository productRepository;
    private final LotRepository lotRepository;
    private final InventoryMovementRepository movementRepository;
    private final AuditService auditService;
    private final CurrentUser currentUser;
    private final AccessControlService accessControl;
    private final EntityManager entityManager;

    public ConsignmentReceiptService(ConsignmentReceiptRepository receiptRepository,
                                     ConsignmentReceiptItemRepository itemRepository,
                                     BranchRepository branchRepository,
                                     ProducerRepository producerRepository,
                                     ProductRepository productRepository,
                                     LotRepository lotRepository,
                                     InventoryMovementRepository movementRepository,
                                     AuditService auditService,
                                     CurrentUser currentUser,
                                     AccessControlService accessControl,
                                     EntityManager entityManager) {
        this.receiptRepository = receiptRepository;
        this.itemRepository = itemRepository;
        this.branchRepository = branchRepository;
        this.producerRepository = producerRepository;
        this.productRepository = productRepository;
        this.lotRepository = lotRepository;
        this.movementRepository = movementRepository;
        this.auditService = auditService;
        this.currentUser = currentUser;
        this.accessControl = accessControl;
        this.entityManager = entityManager;
    }

    @Transactional
    public ConsignmentReceiptResponse create(UUID branchId, ConsignmentReceiptRequest request) {
        return createFromInboundDraft(branchId, request, null);
    }

    @Transactional
    public ConsignmentReceiptResponse createFromInboundDraft(UUID branchId, ConsignmentReceiptRequest request,
                                                              UUID inboundShipmentDraftId) {
        Branch branch = branchRepository.findByIdForUpdate(branchId).orElseThrow(() -> new BranchNotFoundException(branchId));
        requireBranchAccess(branch);
        validateActiveHierarchy(branch);
        branch.requireAllowed(BusinessMode.COMMISSION_AGENT);
        Producer producer = loadProducer(request.producerId(), branch.getCompany().getOrganization().getId());
        Map<UUID, Product> products = loadProducts(request.items(), branch.getCompany().getOrganization().getId());
        ReceivingItemValidator.validate(request.items(), products);
        AppUser actor = entityManager.getReference(AppUser.class, currentUser.userId());
        ConsignmentReceipt receipt = new ConsignmentReceipt(branch.getCompany().getOrganization(),
                branch.getCompany(), branch, producer, request.receiptDate(), trimToNull(request.notes()), actor);
        if (inboundShipmentDraftId != null) receipt.attachInboundShipmentDraft(inboundShipmentDraftId);
        receiptRepository.saveAndFlush(receipt);
        List<ConsignmentReceiptItem> items = createItems(receipt, request.items(), products);
        itemRepository.saveAll(items);
        auditService.record(receipt.getOrganization().getId(), branchId, AuditEntityType.CONSIGNMENT_RECEIPT,
                receipt.getId(), AuditAction.CREATE,
                Map.of("receiptNumber", receipt.getReceiptNumber(), "itemCount", items.size()));
        return toResponse(receipt, items);
    }

    @Transactional
    public ConsignmentReceiptResponse update(UUID id, ConsignmentReceiptRequest request) {
        ConsignmentReceipt receipt = getForUpdate(id);
        requireReceiptAccess(receipt);
        if (receipt.getStatus() != ConsignmentReceiptStatus.DRAFT) {
            throw new InvalidConsignmentReceiptStateException("Only a DRAFT consignment receipt can be updated");
        }
        Branch branch = branchRepository.findByIdForUpdate(receipt.getBranch().getId()).orElse(receipt.getBranch());
        validateActiveHierarchy(branch);
        branch.requireAllowed(BusinessMode.COMMISSION_AGENT);
        Producer producer = loadProducer(request.producerId(), receipt.getOrganization().getId());
        Map<UUID, Product> products = loadProducts(request.items(), receipt.getOrganization().getId());
        ReceivingItemValidator.validate(request.items(), products);
        receipt.updateDraft(producer, request.receiptDate(), trimToNull(request.notes()));
        receiptRepository.saveAndFlush(receipt);
        itemRepository.deleteDraftItemsByReceiptId(id);
        List<ConsignmentReceiptItem> items = createItems(receipt, request.items(), products);
        itemRepository.saveAll(items);
        auditService.record(receipt.getOrganization().getId(), receipt.getBranch().getId(),
                AuditEntityType.CONSIGNMENT_RECEIPT, id, AuditAction.UPDATE,
                Map.of("receiptNumber", receipt.getReceiptNumber(), "itemCount", items.size()));
        return toResponse(receipt, items);
    }

    @Transactional(readOnly = true)
    public List<ConsignmentReceiptResponse> findByBranch(UUID branchId) {
        Branch branch = branchRepository.findById(branchId).orElseThrow(() -> new BranchNotFoundException(branchId));
        requireBranchAccess(branch);
        return loadResponses(receiptRepository
                .findAllByBranchIdAndOrganizationIdOrderByReceiptDateDescCreatedAtDesc(
                        branchId, currentUser.organizationId()));
    }

    @Transactional(readOnly = true)
    public Page<ConsignmentReceiptResponse> search(UUID branchId, ConsignmentReceiptStatus status,
            LocalDate from, LocalDate to, String receiptNumber, UUID producerId, int page, int size) {
        Branch branch = branchRepository.findById(branchId).orElseThrow(() -> new BranchNotFoundException(branchId));
        requireBranchAccess(branch);
        if (from != null && to != null && from.isAfter(to)) throw new InvalidDateRangeException();
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100),
                Sort.by(Sort.Order.desc("receiptDate"), Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
        Page<ConsignmentReceipt> result = receiptRepository.findAll(searchSpecification(
                branchId, currentUser.organizationId(), status, from, to, trimToEmpty(receiptNumber), producerId), pageable);
        return new PageImpl<>(loadResponses(result.getContent()), pageable, result.getTotalElements());
    }

    @Transactional(readOnly = true)
    public ConsignmentReceiptResponse findById(UUID id) {
        ConsignmentReceipt receipt = receiptRepository.findByIdAndOrganizationId(id, currentUser.organizationId())
                .orElseThrow(() -> new ConsignmentReceiptNotFoundException(id));
        requireReceiptAccess(receipt);
        return toResponse(receipt, itemRepository.findAllByReceiptIdOrderById(id));
    }

    @Transactional
    public ConsignmentReceiptResponse complete(UUID id) {
        ConsignmentReceipt receipt = getForUpdate(id);
        requireReceiptAccess(receipt);
        if (receipt.getStatus() != ConsignmentReceiptStatus.DRAFT) {
            throw new InvalidConsignmentReceiptStateException("Only a DRAFT consignment receipt can be completed");
        }
        Branch branch = branchRepository.findByIdForUpdate(receipt.getBranch().getId()).orElse(receipt.getBranch());
        validateActiveHierarchy(branch);
        branch.requireAllowed(BusinessMode.COMMISSION_AGENT);
        loadProducer(receipt.getProducer().getId(), receipt.getOrganization().getId());
        List<ConsignmentReceiptItem> items = itemRepository.findAllByReceiptIdOrderById(id);
        if (items.isEmpty()) {
            throw new InvalidConsignmentReceiptStateException("A consignment receipt without items cannot be completed");
        }
        for (ConsignmentReceiptItem item : items) {
            requireSameOrganization(item.getProduct().getOrganization().getId(), receipt.getOrganization().getId());
            if (!item.getProduct().isActive()) throw new InactiveMasterDataException("Product", item.getProduct().getId());
            if (item.getProduct().getDefaultUnit() != item.getUnit()) {
                throw new ProductUnitMismatchException(item.getProduct().getId(),
                        item.getProduct().getDefaultUnit(), item.getUnit());
            }
        }
        try {
            Instant occurredAt = Instant.now();
            List<Lot> lots = lotRepository.saveAllAndFlush(items.stream()
                    .map(item -> new Lot(receipt, item, null, occurredAt)).toList());
            movementRepository.saveAll(lots.stream()
                    .map(lot -> new InventoryMovement(lot, InventoryMovementType.CONSIGNMENT_RECEIPT,
                            lot.getReceivedQuantity(), ITEM_REFERENCE,
                            lot.getConsignmentReceiptItem().getId(), occurredAt)).toList());
            receipt.complete(entityManager.getReference(AppUser.class, currentUser.userId()), occurredAt);
            receiptRepository.saveAndFlush(receipt);
            auditService.record(receipt.getOrganization().getId(), receipt.getBranch().getId(),
                    AuditEntityType.CONSIGNMENT_RECEIPT, receipt.getId(), AuditAction.COMPLETE,
                    Map.of("fromStatus", ConsignmentReceiptStatus.DRAFT,
                            "toStatus", ConsignmentReceiptStatus.COMPLETED, "itemCount", items.size()));
            return toResponse(receipt, items);
        } catch (DataIntegrityViolationException exception) {
            throw ConsignmentReceiptConflictException.completion();
        }
    }

    @Transactional
    public ConsignmentReceiptResponse reverse(UUID id, ReverseConsignmentReceiptRequest request) {
        ConsignmentReceipt receipt = getForUpdate(id);
        requireReceiptAccess(receipt);
        if (receipt.getStatus() != ConsignmentReceiptStatus.COMPLETED) {
            throw new InvalidConsignmentReceiptStateException("Only a COMPLETED consignment receipt can be reversed");
        }
        List<ConsignmentReceiptItem> items = itemRepository.findAllByReceiptIdOrderById(id);
        List<Lot> lots = lotRepository.findAllByConsignmentReceiptIdForReversal(id);
        if (items.isEmpty() || lots.size() != items.size()) throw ConsignmentReceiptConflictException.reversal();
        List<UUID> lotIds = lots.stream().map(Lot::getId).toList();
        if (lots.stream().anyMatch(lot -> !lot.isActive())
                || movementRepository.existsByLotIdInAndMovementTypeNot(
                        lotIds, InventoryMovementType.CONSIGNMENT_RECEIPT)) {
            throw ConsignmentReceiptConflictException.reversal();
        }
        Map<UUID, BigDecimal> remaining = movementRepository.summarizeRemainingByLotIds(lotIds).stream()
                .collect(Collectors.toMap(LotRemainingProjection::getLotId,
                        LotRemainingProjection::getRemainingQuantity));
        if (lots.stream().anyMatch(lot -> lot.getReceivedQuantity().compareTo(
                remaining.getOrDefault(lot.getId(), BigDecimal.ZERO)) != 0)) {
            throw ConsignmentReceiptConflictException.reversal();
        }
        Set<UUID> itemIds = items.stream().map(ConsignmentReceiptItem::getId).collect(Collectors.toSet());
        List<InventoryMovement> originals = movementRepository.findAllByMovementTypeAndReferenceTypeAndReferenceIdIn(
                InventoryMovementType.CONSIGNMENT_RECEIPT, ITEM_REFERENCE, itemIds);
        Map<UUID, InventoryMovement> originalByLot = originals.stream().collect(Collectors.toMap(
                movement -> movement.getLot().getId(), Function.identity(), (left, right) -> {
                    throw ConsignmentReceiptConflictException.reversal();
                }));
        if (originals.size() != lots.size() || lots.stream().anyMatch(lot -> {
            InventoryMovement movement = originalByLot.get(lot.getId());
            return movement == null || movement.getQuantity().compareTo(lot.getReceivedQuantity()) != 0
                    || !lot.getConsignmentReceiptItem().getId().equals(movement.getReferenceId());
        })) throw ConsignmentReceiptConflictException.reversal();
        try {
            Instant now = Instant.now();
            movementRepository.saveAllAndFlush(lots.stream().map(lot -> {
                InventoryMovement original = originalByLot.get(lot.getId());
                return new InventoryMovement(lot, InventoryMovementType.CONSIGNMENT_RECEIPT_REVERSAL,
                        original.getQuantity().negate(), MOVEMENT_REFERENCE, original.getId(), now);
            }).toList());
            lots.forEach(Lot::deactivate);
            lotRepository.saveAllAndFlush(lots);
            receipt.reverse(entityManager.getReference(AppUser.class, currentUser.userId()), now, request.reason());
            receiptRepository.saveAndFlush(receipt);
            auditService.record(receipt.getOrganization().getId(), receipt.getBranch().getId(),
                    AuditEntityType.CONSIGNMENT_RECEIPT, receipt.getId(), AuditAction.REVERSE,
                    Map.of("fromStatus", ConsignmentReceiptStatus.COMPLETED,
                            "toStatus", ConsignmentReceiptStatus.REVERSED,
                            "receiptNumber", receipt.getReceiptNumber(), "itemCount", items.size()));
            return toResponse(receipt, items);
        } catch (DataIntegrityViolationException | PessimisticLockingFailureException exception) {
            throw ConsignmentReceiptConflictException.reversal();
        }
    }

    private ConsignmentReceipt getForUpdate(UUID id) {
        return receiptRepository.findByIdForUpdate(id, currentUser.organizationId())
                .orElseThrow(() -> new ConsignmentReceiptNotFoundException(id));
    }

    private void requireReceiptAccess(ConsignmentReceipt receipt) {
        if (!receipt.getOrganization().getId().equals(currentUser.organizationId())
                || !accessControl.branch(receipt.getBranch().getId())) throw new AccessDeniedException("Access denied");
    }

    private void requireBranchAccess(Branch branch) {
        if (!branch.getCompany().getOrganization().getId().equals(currentUser.organizationId())
                || !accessControl.branch(branch.getId())) throw new AccessDeniedException("Access denied");
    }

    private static void validateActiveHierarchy(Branch branch) {
        if (!branch.isActive()) throw new InactiveMasterDataException("Branch", branch.getId());
        if (!branch.getCompany().isActive()) throw new InactiveMasterDataException("Company", branch.getCompany().getId());
        if (!branch.getCompany().getOrganization().isActive()) {
            throw new InactiveMasterDataException("Organization", branch.getCompany().getOrganization().getId());
        }
    }

    private Producer loadProducer(UUID id, UUID organizationId) {
        Producer producer = producerRepository.findById(id).orElseThrow(() -> new ProducerNotFoundException(id));
        requireSameOrganization(producer.getOrganization().getId(), organizationId);
        if (!producer.isActive()) throw new InactiveMasterDataException("Producer", id);
        return producer;
    }

    private Map<UUID, Product> loadProducts(List<ConsignmentReceiptItemRequest> requests, UUID organizationId) {
        Set<UUID> ids = requests.stream().map(ConsignmentReceiptItemRequest::productId).collect(Collectors.toSet());
        Map<UUID, Product> products = productRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));
        for (UUID id : ids) {
            Product product = products.get(id);
            if (product == null) throw new ProductNotFoundException(id);
            requireSameOrganization(product.getOrganization().getId(), organizationId);
            if (!product.isActive()) throw new InactiveMasterDataException("Product", id);
        }
        return products;
    }

    private static List<ConsignmentReceiptItem> createItems(ConsignmentReceipt receipt,
            List<ConsignmentReceiptItemRequest> requests, Map<UUID, Product> products) {
        return requests.stream().map(item -> new ConsignmentReceiptItem(receipt, products.get(item.productId()),
                item.quantity(), item.unit(), item.unitWeightKg(), item.grossWeightKg(), item.tareWeightKg(),
                item.netWeightKg(), trimToNull(item.notes()))).toList();
    }

    private List<ConsignmentReceiptResponse> loadResponses(List<ConsignmentReceipt> receipts) {
        if (receipts.isEmpty()) return List.of();
        Map<UUID, List<ConsignmentReceiptItem>> items = itemRepository
                .findAllByReceiptIdIn(receipts.stream().map(ConsignmentReceipt::getId).toList()).stream()
                .collect(Collectors.groupingBy(item -> item.getReceipt().getId()));
        return receipts.stream().map(receipt -> toResponse(receipt,
                items.getOrDefault(receipt.getId(), List.of()))).toList();
    }

    private static ConsignmentReceiptResponse toResponse(ConsignmentReceipt receipt,
                                                          List<ConsignmentReceiptItem> items) {
        return new ConsignmentReceiptResponse(receipt.getId(), receipt.getOrganization().getId(),
                receipt.getCompany().getId(), receipt.getBranch().getId(), receipt.getProducer().getId(),
                receipt.getReceiptNumber(), receipt.getReceiptDate(), receipt.getStatus(), receipt.getNotes(),
                receipt.getCreatedBy().getId(), id(receipt.getCompletedBy()), receipt.getCompletedAt(),
                id(receipt.getReversedBy()), receipt.getReversedAt(), receipt.getReversalReason(),
                receipt.getCreatedAt(), receipt.getUpdatedAt(), items.stream().map(item ->
                        new ConsignmentReceiptItemResponse(item.getId(), item.getProduct().getId(),
                                item.getQuantity(), item.getUnit(), item.getUnitWeightKg(), item.getGrossWeightKg(),
                                item.getTareWeightKg(), item.getNetWeightKg(), item.getNotes())).toList());
    }

    private static UUID id(AppUser user) { return user == null ? null : user.getId(); }
    private static void requireSameOrganization(UUID actual, UUID expected) {
        if (!actual.equals(expected)) throw new TenantBoundaryViolationException(
                "Resource does not belong to the receipt organization");
    }
    private static String trimToNull(String value) { return value == null || value.isBlank() ? null : value.trim(); }
    private static String trimToEmpty(String value) { return value == null ? "" : value.trim(); }

    private static Specification<ConsignmentReceipt> searchSpecification(UUID branchId, UUID organizationId,
            ConsignmentReceiptStatus status, LocalDate from, LocalDate to, String receiptNumber, UUID producerId) {
        return (root, query, builder) -> {
            List<jakarta.persistence.criteria.Predicate> predicates = new ArrayList<>();
            predicates.add(builder.equal(root.get("branch").get("id"), branchId));
            predicates.add(builder.equal(root.get("organization").get("id"), organizationId));
            if (status != null) predicates.add(builder.equal(root.get("status"), status));
            if (from != null) predicates.add(builder.greaterThanOrEqualTo(root.get("receiptDate"), from));
            if (to != null) predicates.add(builder.lessThanOrEqualTo(root.get("receiptDate"), to));
            if (!receiptNumber.isBlank()) predicates.add(builder.like(builder.lower(root.get("receiptNumber")),
                    builder.lower(builder.literal("%" + receiptNumber + "%"))));
            if (producerId != null) predicates.add(builder.equal(root.get("producer").get("id"), producerId));
            return builder.and(predicates.toArray(jakarta.persistence.criteria.Predicate[]::new));
        };
    }
}
