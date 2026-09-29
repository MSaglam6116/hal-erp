package com.halerp.backend.hks.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.*;
import com.halerp.backend.consignment.api.dto.*;
import com.halerp.backend.consignment.application.ConsignmentReceiptService;
import com.halerp.backend.hks.api.dto.*;
import com.halerp.backend.hks.domain.*;
import com.halerp.backend.hks.persistence.*;
import com.halerp.backend.organization.application.BranchNotFoundException;
import com.halerp.backend.organization.domain.*;
import com.halerp.backend.organization.persistence.BranchRepository;
import com.halerp.backend.producer.domain.Producer;
import com.halerp.backend.producer.persistence.ProducerRepository;
import com.halerp.backend.product.domain.Product;
import com.halerp.backend.product.persistence.ProductRepository;
import com.halerp.backend.receiving.api.dto.*;
import com.halerp.backend.receiving.application.GoodsReceiptService;
import com.halerp.backend.shared.security.*;
import com.halerp.backend.user.domain.AppUser;
import jakarta.persistence.EntityManager;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class InboundShipmentWorkflowService {
    private final InboundShipmentDraftRepository drafts;
    private final InboundShipmentLineRepository lines;
    private final InboundShipmentSourceRepository sources;
    private final HksIncomingObservationRepository observations;
    private final HksAccountRepository accounts;
    private final HksWorkplaceMappingRepository workplaces;
    private final HksProductMappingRepository productMappings;
    private final BranchRepository branches;
    private final ProducerRepository producers;
    private final ProductRepository products;
    private final GoodsReceiptService goodsReceipts;
    private final ConsignmentReceiptService consignmentReceipts;
    private final CurrentUser currentUser;
    private final AccessControlService accessControl;
    private final EntityManager entityManager;
    private final AuditService audit;

    public InboundShipmentWorkflowService(InboundShipmentDraftRepository drafts,
            InboundShipmentLineRepository lines, InboundShipmentSourceRepository sources,
            HksIncomingObservationRepository observations, HksAccountRepository accounts,
            HksWorkplaceMappingRepository workplaces, HksProductMappingRepository productMappings,
            BranchRepository branches, ProducerRepository producers, ProductRepository products,
            GoodsReceiptService goodsReceipts, ConsignmentReceiptService consignmentReceipts,
            CurrentUser currentUser, AccessControlService accessControl, EntityManager entityManager,
            AuditService audit) {
        this.drafts = drafts; this.lines = lines; this.sources = sources; this.observations = observations;
        this.accounts = accounts; this.workplaces = workplaces; this.productMappings = productMappings;
        this.branches = branches; this.producers = producers; this.products = products;
        this.goodsReceipts = goodsReceipts; this.consignmentReceipts = consignmentReceipts;
        this.currentUser = currentUser; this.accessControl = accessControl; this.entityManager = entityManager;
        this.audit = audit;
    }

    @Transactional
    public InboundShipmentDraftResponse create(UUID accountId, CreateInboundShipmentDraftRequest request) {
        UUID organizationId = currentUser.organizationId();
        HksAccount account = accounts.findByIdForUpdate(accountId, organizationId)
                .orElseThrow(HksResourceNotFoundException::new);
        Branch branch = branches.findByIdForUpdate(request.branchId())
                .orElseThrow(() -> new BranchNotFoundException(request.branchId()));
        requireBranch(branch, organizationId);
        List<HksIncomingObservation> selected = observations.findAllByIdInAndOrganizationId(
                new LinkedHashSet<>(request.observationIds()), organizationId);
        if (selected.size() != new LinkedHashSet<>(request.observationIds()).size()
                || selected.stream().anyMatch(o -> !o.getAccount().getId().equals(accountId))) {
            throw new HksResourceNotFoundException();
        }
        for (HksIncomingObservation observation : selected) {
            if (sources.existsByObservationId(observation.getId())
                    || !observations.findDraftIdsByCorrelation(organizationId, accountId,
                        observation.getSourceOperation(), observation.getCorrelationKey()).isEmpty()) {
                throw new HksConfigurationConflictException("Incoming observation is already assigned to a draft");
            }
        }
        boolean ambiguous = ambiguousGrouping(selected);
        String groupingKey = groupingKey(selected);
        AppUser actor = actor();
        InboundShipmentDraft draft = new InboundShipmentDraft(account.getOrganization(), account, branch,
                groupingKey, common(selected, HksIncomingObservation::getVehiclePlate),
                common(selected, HksIncomingObservation::getDocumentNumber),
                common(selected, HksIncomingObservation::getNotificationDateRaw),
                common(selected, o -> first(o.getSenderName(), o.getProducerName(), o.getOwnerName())),
                ambiguous, actor);
        drafts.saveAndFlush(draft);
        Instant now = Instant.now();
        for (HksIncomingObservation observation : selected) {
            sources.save(new InboundShipmentSource(draft, observation, HksIncomingSourceRole.PRIMARY, now));
        }
        Map<String, HksIncomingObservation> lineSources = new LinkedHashMap<>();
        for (HksIncomingObservation observation : selected) {
            String lineKey = lineKey(observation);
            HksIncomingObservation prior = lineSources.putIfAbsent(lineKey, observation);
            if (prior != null && !prior.getContentHash().equals(observation.getContentHash())) ambiguous = true;
        }
        List<InboundShipmentLine> draftLines = lineSources.entrySet().stream()
                .map(entry -> new InboundShipmentLine(draft, entry.getValue(), entry.getKey())).toList();
        lines.saveAll(draftLines);
        resolveParty(draft, selected, request.producerId());
        resolveWorkplace(draft, selected, request.workplaceMappingId());
        resolveProducts(draftLines, organizationId, accountId);
        refreshStatus(draft, draftLines);
        audit.record(organizationId, branch.getId(), AuditEntityType.HKS_INBOUND_SHIPMENT, draft.getId(),
                AuditAction.CREATE, Map.of("sourceCount", selected.size(), "lineCount", draftLines.size(),
                        "groupingAmbiguous", ambiguous, "draftStatus", draft.getStatus()));
        return response(draft, draftLines, selected.stream().map(HksIncomingObservation::getId).toList());
    }

    @Transactional(readOnly = true)
    public List<InboundShipmentDraftResponse> list(UUID branchId, InboundShipmentStatus status) {
        Branch branch = branches.findById(branchId).orElseThrow(() -> new BranchNotFoundException(branchId));
        requireBranch(branch, currentUser.organizationId());
        List<InboundShipmentDraft> result = status == null
                ? drafts.findAllByOrganizationIdAndBranchIdOrderByCreatedAtDesc(currentUser.organizationId(), branchId)
                : drafts.findAllByOrganizationIdAndBranchIdAndStatusOrderByCreatedAtDesc(currentUser.organizationId(), branchId, status);
        return result.stream().map(this::response).toList();
    }

    @Transactional(readOnly = true)
    public InboundShipmentDraftResponse find(UUID id) { return response(get(id)); }

    @Transactional(readOnly = true)
    public EnrichmentContext enrichmentContext(UUID id) {
        InboundShipmentDraft draft = get(id);
        requireEvidenceMutable(draft);
        return new EnrichmentContext(draft.getId(), draft.getAccount().getId(), draft.getVehiclePlate(),
                draft.getDocumentNumber(), draft.getNotificationDateRaw());
    }

    @Transactional
    public InboundShipmentDraftResponse resolve(UUID id, ResolveInboundShipmentRequest request) {
        InboundShipmentDraft draft = getForUpdate(id);
        requireEvidenceMutable(draft);
        List<InboundShipmentSource> sourceRows = sources.findAllByDraftIdOrderByAttachedAtAscIdAsc(id);
        List<HksIncomingObservation> sourceObservations = sourceRows.stream().map(InboundShipmentSource::getObservation).toList();
        resolveParty(draft, sourceObservations, request.producerId());
        resolveWorkplace(draft, sourceObservations, request.workplaceMappingId());
        List<InboundShipmentLine> draftLines = lines.findAllByDraftIdOrderById(id);
        resolveProducts(draftLines, draft.getOrganization().getId(), draft.getAccount().getId());
        refreshStatus(draft, draftLines);
        audit.record(draft.getOrganization().getId(), draft.getBranch().getId(),
                AuditEntityType.HKS_INBOUND_SHIPMENT, id, AuditAction.UPDATE,
                Map.of("resolutionStatus", draft.getStatus(), "lineCount", draftLines.size()));
        return response(draft, draftLines, sourceObservations.stream().map(HksIncomingObservation::getId).toList());
    }

    @Transactional
    public InboundShipmentDraftResponse verifyLine(UUID draftId, UUID lineId,
            VerifyInboundShipmentLineRequest request) {
        InboundShipmentDraft draft = getForUpdate(draftId);
        requireEvidenceMutable(draft);
        InboundShipmentLine line = lines.findForUpdate(lineId, draftId).orElseThrow(HksResourceNotFoundException::new);
        Instant now = Instant.now();
        try {
            line.verify(request.measuredGrossWeight(), request.measuredTareWeight(), request.measuredNetWeight(),
                    request.acceptedQuantity(), request.rejectedQuantity(), request.discrepancyReason(), request.note(),
                    actor(), now);
        } catch (IllegalArgumentException | IllegalStateException exception) {
            throw new HksInvalidRequestException(exception.getMessage());
        }
        lines.saveAndFlush(line);
        List<InboundShipmentLine> draftLines = lines.findAllByDraftIdOrderById(draftId);
        refreshStatus(draft, draftLines);
        audit.record(draft.getOrganization().getId(), draft.getBranch().getId(),
                AuditEntityType.HKS_INBOUND_SHIPMENT, draftId, AuditAction.VERIFY,
                safeQuantityMetadata(line));
        return response(draft, draftLines, sourceIds(draftId));
    }

    @Transactional
    public InboundShipmentDraftResponse acknowledgeRemoteChange(UUID id) {
        InboundShipmentDraft draft = getForUpdate(id);
        requireEvidenceMutable(draft);
        draft.acknowledgeRemoteChange();
        List<InboundShipmentLine> draftLines = lines.findAllByDraftIdOrderById(id);
        refreshStatus(draft, draftLines);
        audit.record(draft.getOrganization().getId(), draft.getBranch().getId(),
                AuditEntityType.HKS_INBOUND_SHIPMENT, id, AuditAction.CONFIRM,
                Map.of("remoteChanged", true, "draftStatus", draft.getStatus()));
        return response(draft, draftLines, sourceIds(id));
    }

    @Transactional
    public InboundShipmentDraftResponse attachEnrichment(UUID id,
            HksIncomingObservationWriter.WriteResult persisted, HksIncomingSourceRole role) {
        InboundShipmentDraft draft = getForUpdate(id);
        requireEvidenceMutable(draft);
        List<InboundShipmentLine> draftLines = new ArrayList<>(lines.findAllByDraftIdOrderById(id));
        Set<String> existingKeys = draftLines.stream().map(InboundShipmentLine::getLineKey).collect(Collectors.toSet());
        Instant now = Instant.now();
        for (HksIncomingObservation observation : persisted.observations()) {
            if (!observation.getAccount().getId().equals(draft.getAccount().getId())) throw new HksResourceNotFoundException();
            if (!sources.existsByObservationId(observation.getId())) {
                sources.save(new InboundShipmentSource(draft, observation, role, now));
            }
            String key = lineKey(observation);
            if (observation.getDeclaredQuantity() != null && existingKeys.add(key)) {
                InboundShipmentLine line = new InboundShipmentLine(draft, observation, key);
                lines.save(line);
                draftLines.add(line);
            }
        }
        resolveProducts(draftLines, draft.getOrganization().getId(), draft.getAccount().getId());
        refreshStatus(draft, draftLines);
        audit.record(draft.getOrganization().getId(), draft.getBranch().getId(),
                AuditEntityType.HKS_INBOUND_SHIPMENT, id, AuditAction.IMPORT,
                Map.of("operation", role, "observationCount", persisted.observations().size(),
                        "newObservationCount", persisted.newCount(), "replayCount", persisted.replayCount()));
        return response(draft, draftLines, sourceIds(id));
    }

    @Transactional
    public InboundShipmentDraftResponse convert(UUID id, ConvertInboundShipmentRequest request) {
        InboundShipmentDraft draft = getForUpdate(id);
        if (draft.getStatus() == InboundShipmentStatus.CONVERTED) {
            if (draft.getConvertedReceiptType() != request.receiptType()) {
                throw new HksConfigurationConflictException("Inbound draft was already converted to another receipt type");
            }
            return response(draft);
        }
        if (draft.getStatus() != InboundShipmentStatus.VERIFIED || draft.isRemoteChangedAfterVerification()) {
            throw new HksConfigurationConflictException("Inbound draft must be fully verified before conversion");
        }
        if (draft.getProducer() == null || draft.getPartyResolutionStatus() != InboundResolutionStatus.MATCHED
                || draft.getWorkplaceResolutionStatus() != InboundResolutionStatus.MATCHED) {
            throw new HksConfigurationConflictException("Party and workplace resolution must be complete");
        }
        BusinessMode businessMode = request.receiptType() == InboundReceiptType.PURCHASE
                ? BusinessMode.TRADER : BusinessMode.COMMISSION_AGENT;
        draft.getBranch().requireAllowed(businessMode);
        List<InboundShipmentLine> accepted = lines.findAllByDraftIdOrderById(id).stream()
                .filter(line -> line.getAcceptedQuantity() != null && line.getAcceptedQuantity().signum() > 0).toList();
        if (accepted.isEmpty()) throw new HksConfigurationConflictException("At least one accepted line is required for conversion");
        if (accepted.stream().anyMatch(line -> line.getVerificationStatus() != InboundVerificationStatus.VERIFIED
                || line.getProductResolutionStatus() != InboundResolutionStatus.MATCHED || line.getProduct() == null)) {
            throw new HksConfigurationConflictException("Every accepted line must be verified and mapped");
        }
        record Aggregate(Product product, BigDecimal quantity, BigDecimal gross, BigDecimal tare, BigDecimal net) {}
        Map<UUID, Aggregate> grouped = new LinkedHashMap<>();
        for (InboundShipmentLine line : accepted) {
            Product product = line.getProduct();
            grouped.merge(product.getId(), new Aggregate(product, line.getAcceptedQuantity(),
                    line.getMeasuredGrossWeight(), line.getMeasuredTareWeight(), line.getMeasuredNetWeight()),
                    (left, right) -> new Aggregate(left.product(), left.quantity().add(right.quantity()),
                            sum(left.gross(), right.gross()), sum(left.tare(), right.tare()), sum(left.net(), right.net())));
        }
        UUID receiptId;
        String note = "HKS gelen taslağı: " + draft.getId();
        if (request.receiptType() == InboundReceiptType.PURCHASE) {
            List<CreateGoodsReceiptItemRequest> items = grouped.values().stream().map(item ->
                    new CreateGoodsReceiptItemRequest(item.product().getId(), item.quantity(),
                            item.product().getDefaultUnit(), null, item.gross(), item.tare(), item.net(), null, null)).toList();
            receiptId = goodsReceipts.createFromInboundDraft(draft.getBranch().getId(),
                    new CreateGoodsReceiptRequest(draft.getProducer().getId(), request.receiptDate(), note, items, Set.of()),
                    draft.getId()).id();
        } else {
            List<ConsignmentReceiptItemRequest> items = grouped.values().stream().map(item ->
                    new ConsignmentReceiptItemRequest(item.product().getId(), item.quantity(),
                            item.product().getDefaultUnit(), null, item.gross(), item.tare(), item.net(), null)).toList();
            receiptId = consignmentReceipts.createFromInboundDraft(draft.getBranch().getId(),
                    new ConsignmentReceiptRequest(draft.getProducer().getId(), request.receiptDate(), note, items),
                    draft.getId()).id();
        }
        draft.convert(request.receiptType(), receiptId, actor(), Instant.now());
        drafts.saveAndFlush(draft);
        audit.record(draft.getOrganization().getId(), draft.getBranch().getId(),
                AuditEntityType.HKS_INBOUND_SHIPMENT, id, AuditAction.CONFIRM,
                Map.of("receiptType", request.receiptType(), "convertedReceiptId", receiptId,
                        "draftStatus", draft.getStatus(), "lineCount", accepted.size()));
        return response(draft);
    }

    @Transactional
    public InboundShipmentDraftResponse cancel(UUID id, CancelInboundShipmentRequest request) {
        InboundShipmentDraft draft = getForUpdate(id);
        draft.cancel(actor(), Instant.now(), request.reason());
        audit.record(draft.getOrganization().getId(), draft.getBranch().getId(),
                AuditEntityType.HKS_INBOUND_SHIPMENT, id, AuditAction.CANCEL,
                Map.of("draftStatus", draft.getStatus()));
        return response(draft);
    }

    private static void requireEvidenceMutable(InboundShipmentDraft draft) {
        if (draft.getStatus() == InboundShipmentStatus.CONVERTED
                || draft.getStatus() == InboundShipmentStatus.CANCELLED) {
            throw new HksConfigurationConflictException(
                    "Converted or cancelled incoming HKS evidence is immutable");
        }
    }

    private void resolveParty(InboundShipmentDraft draft, List<HksIncomingObservation> sourceRows, UUID explicitProducerId) {
        UUID organizationId = draft.getOrganization().getId();
        if (explicitProducerId != null) {
            Producer producer = producers.findById(explicitProducerId).filter(p -> p.getOrganization().getId().equals(organizationId))
                    .orElseThrow(HksResourceNotFoundException::new);
            draft.resolveParty(producer, InboundResolutionStatus.MATCHED);
            return;
        }
        Set<String> identifiers = sourceRows.stream().map(o -> first(o.getProducerIdentifier(), o.getOwnerIdentifier(), o.getSenderIdentifier()))
                .filter(Objects::nonNull).collect(Collectors.toCollection(LinkedHashSet::new));
        if (identifiers.size() > 1) { draft.resolveParty(null, InboundResolutionStatus.AMBIGUOUS); return; }
        if (identifiers.isEmpty()) { draft.resolveParty(null, InboundResolutionStatus.UNMATCHED); return; }
        String identifier = identifiers.iterator().next();
        Set<Producer> matches = new LinkedHashSet<>();
        matches.addAll(producers.findAllByOrganizationIdAndNationalIdIn(organizationId, List.of(identifier)));
        matches.addAll(producers.findAllByOrganizationIdAndTaxNumberIn(organizationId, List.of(identifier)));
        if (matches.size() == 1) draft.resolveParty(matches.iterator().next(), InboundResolutionStatus.MATCHED);
        else draft.resolveParty(null, matches.isEmpty() ? InboundResolutionStatus.UNMATCHED : InboundResolutionStatus.AMBIGUOUS);
    }

    private void resolveWorkplace(InboundShipmentDraft draft, List<HksIncomingObservation> sourceRows, UUID explicitMappingId) {
        List<HksWorkplaceMapping> candidates = workplaces.findAllByOrganizationIdAndAccountIdAndBranchId(
                draft.getOrganization().getId(), draft.getAccount().getId(), draft.getBranch().getId()).stream()
                .filter(HksWorkplaceMapping::isActive)
                .filter(mapping -> mapping.getVerificationStatus() == HksWorkplaceVerificationStatus.APPROVED).toList();
        if (explicitMappingId != null) {
            HksWorkplaceMapping chosen = candidates.stream().filter(mapping -> mapping.getId().equals(explicitMappingId))
                    .findFirst().orElseThrow(HksResourceNotFoundException::new);
            Set<String> remoteIds = sourceRows.stream().map(HksIncomingObservation::getDestinationWorkplaceExternalId)
                    .filter(Objects::nonNull).collect(Collectors.toSet());
            draft.resolveWorkplace(chosen, remoteIds.isEmpty() || remoteIds.contains(chosen.getExternalId())
                    ? InboundResolutionStatus.MATCHED : InboundResolutionStatus.REQUIRES_REVIEW);
            return;
        }
        Set<String> remoteIds = sourceRows.stream().map(HksIncomingObservation::getDestinationWorkplaceExternalId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        List<HksWorkplaceMapping> exact = candidates.stream()
                .filter(mapping -> remoteIds.contains(mapping.getExternalId())).toList();
        if (exact.size() == 1) draft.resolveWorkplace(exact.getFirst(), InboundResolutionStatus.MATCHED);
        else draft.resolveWorkplace(null, exact.isEmpty() ? InboundResolutionStatus.UNMATCHED : InboundResolutionStatus.AMBIGUOUS);
    }

    private void resolveProducts(List<InboundShipmentLine> draftLines, UUID organizationId, UUID accountId) {
        List<HksProductMapping> approved = productMappings
                .findAllByOrganizationIdAndAccountIdOrderByCreatedAtDesc(organizationId, accountId).stream()
                .filter(mapping -> mapping.getStatus() == HksProductMappingStatus.APPROVED).toList();
        for (InboundShipmentLine line : draftLines) {
            List<HksProductMapping> matching = approved.stream()
                    .filter(mapping -> mapping.getHksProductId().equals(nullToEmpty(line.getRemoteProductId())))
                    .filter(mapping -> mapping.getHksVarietyId().equals(nullToEmpty(line.getRemoteVarietyId())))
                    .filter(mapping -> mapping.getHksQuantityUnitId().equals(nullToEmpty(line.getRemoteQuantityUnitId())))
                    .toList();
            if (matching.size() != 1 || matching.getFirst().getOfficialVariant() == null) {
                line.resolveProduct(null, matching.size() > 1 ? InboundResolutionStatus.AMBIGUOUS : InboundResolutionStatus.UNMATCHED);
                continue;
            }
            Product product = products.findByOrganizationIdAndOfficialVariantId(
                    organizationId, matching.getFirst().getOfficialVariant().getId()).filter(Product::isActive).orElse(null);
            line.resolveProduct(product, product == null ? InboundResolutionStatus.UNMATCHED : InboundResolutionStatus.MATCHED);
        }
        lines.saveAll(draftLines);
    }

    private void refreshStatus(InboundShipmentDraft draft, List<InboundShipmentLine> draftLines) {
        if (draft.getStatus() == InboundShipmentStatus.CONVERTED || draft.getStatus() == InboundShipmentStatus.CANCELLED) return;
        boolean mapped = draft.getPartyResolutionStatus() == InboundResolutionStatus.MATCHED
                && draft.getWorkplaceResolutionStatus() == InboundResolutionStatus.MATCHED
                && !draft.isAmbiguousGrouping()
                && draftLines.stream().allMatch(line -> line.getProductResolutionStatus() == InboundResolutionStatus.MATCHED);
        boolean verified = !draftLines.isEmpty() && draftLines.stream()
                .allMatch(line -> line.getVerificationStatus() == InboundVerificationStatus.VERIFIED);
        if (draft.isRemoteChangedAfterVerification() || !mapped) {
            draft.setWorkflowStatus(InboundShipmentStatus.REQUIRES_REVIEW);
        } else if (verified) {
            draft.markVerified(actor(), Instant.now());
        } else {
            draft.setWorkflowStatus(InboundShipmentStatus.READY_FOR_VERIFICATION);
        }
    }

    private InboundShipmentDraft get(UUID id) {
        InboundShipmentDraft draft = drafts.findByIdAndOrganizationId(id, currentUser.organizationId())
                .orElseThrow(HksResourceNotFoundException::new);
        requireBranch(draft.getBranch(), currentUser.organizationId());
        return draft;
    }
    private InboundShipmentDraft getForUpdate(UUID id) {
        InboundShipmentDraft draft = drafts.findForUpdate(id, currentUser.organizationId())
                .orElseThrow(HksResourceNotFoundException::new);
        requireBranch(draft.getBranch(), currentUser.organizationId());
        return draft;
    }
    private void requireBranch(Branch branch, UUID organizationId) {
        if (!branch.getCompany().getOrganization().getId().equals(organizationId)
                || !accessControl.branch(branch.getId())) throw new AccessDeniedException("Access denied");
    }
    private AppUser actor() { return entityManager.getReference(AppUser.class, currentUser.userId()); }

    private InboundShipmentDraftResponse response(InboundShipmentDraft draft) {
        return response(draft, lines.findAllByDraftIdOrderById(draft.getId()), sourceIds(draft.getId()));
    }
    private InboundShipmentDraftResponse response(InboundShipmentDraft draft, List<InboundShipmentLine> draftLines,
            List<UUID> sourceIds) {
        UUID receiptId = draft.getConvertedReceiptType() == InboundReceiptType.PURCHASE
                ? draft.getConvertedGoodsReceiptId() : draft.getConvertedConsignmentReceiptId();
        return new InboundShipmentDraftResponse(draft.getId(), draft.getAccount().getId(), draft.getBranch().getId(),
                id(draft.getWorkplaceMapping()), id(draft.getProducer()), draft.getStatus(), draft.getVehiclePlate(),
                draft.getDocumentNumber(), draft.getNotificationDateRaw(), draft.getSenderSummary(),
                draft.getPartyResolutionStatus(), draft.getWorkplaceResolutionStatus(), draft.isAmbiguousGrouping(),
                draft.isRemoteChangedAfterVerification(), draft.getConvertedReceiptType(), receiptId,
                draft.getConvertedAt(), draft.getVerifiedAt(), draft.getCreatedAt(), sourceIds,
                draftLines.stream().map(InboundShipmentWorkflowService::lineResponse).toList());
    }
    private List<UUID> sourceIds(UUID draftId) { return sources.findAllByDraftIdOrderByAttachedAtAscIdAsc(draftId).stream()
            .map(source -> source.getObservation().getId()).toList(); }
    private static InboundShipmentLineResponse lineResponse(InboundShipmentLine line) {
        return new InboundShipmentLineResponse(line.getId(), line.getSourceObservation().getId(),
                line.getExternalKunyeNo(), line.getRemoteProductId(), line.getRemoteVarietyId(),
                line.getRemoteQuantityUnitId(), id(line.getProduct()), line.getProductResolutionStatus(),
                line.getDeclaredQuantity(), line.getDeclaredUnit(), line.getMeasuredGrossWeight(),
                line.getMeasuredTareWeight(), line.getMeasuredNetWeight(), line.getAcceptedQuantity(),
                line.getRejectedQuantity(), line.getMissingQuantity(), line.getExcessQuantity(),
                line.getDiscrepancyQuantity(), line.getDiscrepancyReason(), line.getVerificationNote(),
                line.getVerificationStatus(), line.getVerifiedAt());
    }

    private static boolean ambiguousGrouping(List<HksIncomingObservation> rows) {
        return distinct(rows, HksIncomingObservation::getVehiclePlate) > 1
                || distinct(rows, HksIncomingObservation::getDocumentNumber) > 1
                || distinct(rows, HksIncomingObservation::getNotificationDateRaw) > 1
                || distinct(rows, o -> first(o.getProducerIdentifier(), o.getOwnerIdentifier(), o.getSenderIdentifier())) > 1
                || rows.stream().collect(Collectors.groupingBy(HksIncomingObservation::getCorrelationKey)).values().stream()
                    .anyMatch(group -> group.stream().map(HksIncomingObservation::getContentHash).distinct().count() > 1)
                || rows.stream().collect(Collectors.groupingBy(InboundShipmentWorkflowService::lineKey)).values().stream()
                    .anyMatch(group -> group.stream().map(HksIncomingObservation::getContentHash).distinct().count() > 1);
    }
    private static int distinct(List<HksIncomingObservation> rows, Function<HksIncomingObservation, String> field) {
        return (int) rows.stream().map(field).filter(Objects::nonNull).distinct().count();
    }
    private static String groupingKey(List<HksIncomingObservation> rows) {
        return "A:" + rows.getFirst().getAccount().getId() + "|P:" + Objects.toString(common(rows, HksIncomingObservation::getVehiclePlate), "-")
                + "|D:" + Objects.toString(common(rows, HksIncomingObservation::getDocumentNumber), "-")
                + "|T:" + Objects.toString(common(rows, HksIncomingObservation::getNotificationDateRaw), "-");
    }
    private static String lineKey(HksIncomingObservation observation) {
        return observation.getExternalKunyeNo() == null ? "OBS:" + observation.getId() : "K:" + observation.getExternalKunyeNo();
    }
    private static String common(List<HksIncomingObservation> rows, Function<HksIncomingObservation, String> field) {
        List<String> values = rows.stream().map(field).filter(Objects::nonNull).distinct().toList();
        return values.size() == 1 ? values.getFirst() : null;
    }
    private static String first(String... values) { for (String value : values) if (value != null && !value.isBlank()) return value; return null; }
    private static String nullToEmpty(String value) { return value == null ? "" : value; }
    private static BigDecimal sum(BigDecimal left, BigDecimal right) { return left == null ? right : right == null ? left : left.add(right); }
    private static UUID id(Object entity) {
        if (entity == null) return null;
        if (entity instanceof Product value) return value.getId();
        if (entity instanceof Producer value) return value.getId();
        if (entity instanceof HksWorkplaceMapping value) return value.getId();
        throw new IllegalArgumentException("Unsupported entity identity");
    }
    private static Map<String, Object> safeQuantityMetadata(InboundShipmentLine line) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("acceptedQuantity", line.getAcceptedQuantity());
        values.put("rejectedQuantity", line.getRejectedQuantity());
        values.put("discrepancyQuantity", line.getDiscrepancyQuantity());
        if (line.getDiscrepancyReason() != null) values.put("discrepancyReason", line.getDiscrepancyReason());
        return values;
    }

    public record EnrichmentContext(UUID draftId, UUID accountId, String vehiclePlate,
                                    String documentNumber, String notificationDateRaw) {}
}
