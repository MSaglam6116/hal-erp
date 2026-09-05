package com.halerp.backend.commercial.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.AuditAction;
import com.halerp.backend.audit.domain.AuditEntityType;
import com.halerp.backend.commercial.api.dto.*;
import com.halerp.backend.commercial.domain.*;
import com.halerp.backend.commercial.persistence.CommercialChargeDefinitionRepository;
import com.halerp.backend.organization.application.OrganizationNotFoundException;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.organization.persistence.OrganizationRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.access.AccessDeniedException;
import com.halerp.backend.shared.security.CurrentUser;

import java.math.*;
import java.time.LocalDate;
import java.util.*;

@Service
public class CommercialChargeDefinitionService {
    private final CommercialChargeDefinitionRepository definitionRepository;
    private final OrganizationRepository organizationRepository;
    private final AuditService auditService;
    private final CommercialRuleResolver ruleResolver;
    private final CommercialChargeCalculationService calculationService;
    private final CurrentUser currentUser;

    public CommercialChargeDefinitionService(CommercialChargeDefinitionRepository definitionRepository,
                                             OrganizationRepository organizationRepository,
                                             AuditService auditService, CommercialRuleResolver ruleResolver,
                                             CommercialChargeCalculationService calculationService,
                                             CurrentUser currentUser) {
        this.definitionRepository = definitionRepository;
        this.organizationRepository = organizationRepository;
        this.auditService = auditService;
        this.ruleResolver = ruleResolver; this.calculationService = calculationService;
        this.currentUser = currentUser;
    }

    @Transactional
    public CommercialChargeDefinitionResponse create(UUID organizationId,
                                                       CreateCommercialChargeDefinitionRequest request) {
        Organization organization = organizationRepository.findById(organizationId)
                .orElseThrow(() -> new OrganizationNotFoundException(organizationId));
        if (!organization.isActive()) {
            throw new InactiveCommercialOrganizationException(organizationId);
        }
        Values values = validateValues(request);
        validateApplicability(request);
        String code = request.code().trim().toUpperCase(Locale.ROOT);
        if (definitionRepository.existsByOrganizationIdAndCode(organizationId, code)) {
            throw new DuplicateCommercialChargeCodeException(code);
        }
        try {
            CommercialChargeDefinition definition = definitionRepository.saveAndFlush(
                    new CommercialChargeDefinition(organization, code, request.name().trim(), request.chargeType(),
                            request.calculationType(), values.rate(), values.fixedAmount(), request.transactionType(),
                            request.effect(), request.baseType(), request.autoApply(), request.effectiveFrom(),
                            request.effectiveTo()));
            auditService.record(organizationId, null, AuditEntityType.COMMERCIAL_RULE, definition.getId(),
                    AuditAction.CREATE, Map.of("code", definition.getCode()));
            return toResponse(definition);
        } catch (DataIntegrityViolationException exception) {
            throw new DuplicateCommercialChargeCodeException(code);
        }
    }

    @Transactional(readOnly = true)
    public List<CommercialChargeDefinitionResponse> findByOrganization(UUID organizationId) {
        if (!organizationRepository.existsById(organizationId)) throw new OrganizationNotFoundException(organizationId);
        return definitionRepository.findAllByOrganizationIdOrderByNameAsc(organizationId).stream()
                .map(CommercialChargeDefinitionService::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public CommercialChargeDefinitionResponse findById(UUID id) { return toResponse(getDefinition(id)); }

    @Transactional
    public CommercialChargeDefinitionResponse updateActive(UUID id, boolean active) {
        CommercialChargeDefinition definition = getDefinitionForUpdate(id);
        requireCurrentOrganization(definition);
        boolean oldActive = definition.isActive();
        if (oldActive == active) return toResponse(definition);
        definition.setActive(active);
        CommercialChargeDefinition saved = definitionRepository.saveAndFlush(definition);
        auditService.record(saved.getOrganization().getId(), null, AuditEntityType.COMMERCIAL_RULE, saved.getId(),
                active ? AuditAction.ACTIVATE : AuditAction.DEACTIVATE,
                Map.of("fromActive", oldActive, "toActive", active, "code", saved.getCode()));
        return toResponse(saved);
    }

    @Transactional
    public CommercialChargeDefinitionResponse cloneDefinition(
            UUID id, CloneCommercialChargeDefinitionRequest request) {
        CommercialChargeDefinition source = getDefinition(id);
        requireCurrentOrganization(source);
        requireModernDefinition(source);
        validateDateRange(request.effectiveFrom(), request.effectiveTo());
        String code = request.code().trim().toUpperCase(Locale.ROOT);
        UUID organizationId = source.getOrganization().getId();
        if (definitionRepository.existsByOrganizationIdAndCode(organizationId, code)) {
            throw new DuplicateCommercialChargeCodeException(code);
        }
        CommercialChargeDefinition clone = new CommercialChargeDefinition(source.getOrganization(), code,
                request.name().trim(), source.getChargeType(), source.getCalculationType(), source.getRate(),
                source.getFixedAmount(), source.getTransactionType(), source.getEffect(), source.getBaseType(),
                source.getAutoApply(), request.effectiveFrom(), request.effectiveTo());
        clone.setActive(request.active());
        try {
            CommercialChargeDefinition saved = definitionRepository.saveAndFlush(clone);
            auditService.record(organizationId, null, AuditEntityType.COMMERCIAL_RULE, saved.getId(),
                    AuditAction.CREATE, Map.of("code", saved.getCode(), "sourceCode", source.getCode()));
            return toResponse(saved);
        } catch (DataIntegrityViolationException exception) {
            throw new DuplicateCommercialChargeCodeException(code);
        }
    }

    @Transactional
    public CommercialChargeDefinitionResponse expire(UUID id, LocalDate effectiveTo) {
        CommercialChargeDefinition definition = getDefinitionForUpdate(id);
        requireCurrentOrganization(definition); requireModernDefinition(definition);
        validateDateRange(definition.getEffectiveFrom(), effectiveTo);
        if (effectiveTo.equals(definition.getEffectiveTo())) return toResponse(definition);
        definition.expireOn(effectiveTo);
        CommercialChargeDefinition saved = definitionRepository.saveAndFlush(definition);
        auditService.record(saved.getOrganization().getId(), null, AuditEntityType.COMMERCIAL_RULE, saved.getId(),
                AuditAction.UPDATE, Map.of("code", saved.getCode(), "changedFields", List.of("effectiveTo")));
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<CommercialRuleOverlapResponse> findOverlaps(UUID id) {
        CommercialChargeDefinition definition = getDefinition(id);
        requireCurrentOrganization(definition); requireModernDefinition(definition);
        return definitionRepository.findOverlaps(definition.getOrganization().getId(), definition.getId(),
                definition.getTransactionType(), definition.getChargeType(), definition.getEffect(),
                definition.getBaseType(), definition.getAutoApply(), definition.getEffectiveFrom(),
                definition.getEffectiveTo()).stream().map(CommercialChargeDefinitionService::toOverlapResponse).toList();
    }

    @Transactional(readOnly = true)
    public CommercialRulePreviewResponse preview(UUID organizationId, CommercialRulePreviewRequest request) {
        requireCurrentOrganization(organizationId);
        if (!organizationRepository.existsById(organizationId)) throw new OrganizationNotFoundException(organizationId);
        BigDecimal baseAmount = CommercialChargeCalculationService.money(request.baseAmount());
        List<CommercialRulePreviewItemResponse> items = ruleResolver.resolveForPreview(
                organizationId, request.transactionType(), request.transactionDate(),
                request.selectedManualCommercialRuleIds()).stream().map(definition -> {
            CommercialChargeCalculation calculation = calculationService.calculate(definition, baseAmount);
            return new CommercialRulePreviewItemResponse(definition.getId(), definition.getCode(),
                    definition.getName(), definition.getChargeType(), definition.getCalculationType(),
                    definition.getEffect(), definition.getBaseType(), calculation.rate(), calculation.fixedAmount(),
                    Boolean.TRUE.equals(definition.getAutoApply()), calculation.baseAmount(), calculation.amount(), calculation.signedAmount());
        }).toList();
        BigDecimal automatic = CommercialChargeCalculationService.signedMoney(items.stream()
                .filter(CommercialRulePreviewItemResponse::autoApply)
                .map(CommercialRulePreviewItemResponse::signedAmount).reduce(BigDecimal.ZERO, BigDecimal::add));
        BigDecimal manual = CommercialChargeCalculationService.signedMoney(items.stream()
                .filter(item -> !item.autoApply())
                .map(CommercialRulePreviewItemResponse::signedAmount).reduce(BigDecimal.ZERO, BigDecimal::add));
        BigDecimal total = CommercialChargeCalculationService.signedMoney(automatic.add(manual));
        return new CommercialRulePreviewResponse(request.transactionType(), request.transactionDate(),
                baseAmount, items, automatic, manual, total, baseAmount.add(total).setScale(2));
    }

    private CommercialChargeDefinition getDefinition(UUID id) {
        return definitionRepository.findById(id)
                .orElseThrow(() -> new CommercialChargeDefinitionNotFoundException(id));
    }
    private CommercialChargeDefinition getDefinitionForUpdate(UUID id) {
        return definitionRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new CommercialChargeDefinitionNotFoundException(id));
    }

    private static Values validateValues(CreateCommercialChargeDefinitionRequest request) {
        if (request.calculationType() == CommercialCalculationType.PERCENTAGE) {
            if (request.ratePercent() == null || request.fixedAmount() != null) {
                throw new InvalidCommercialChargeConfigurationException(
                        "PERCENTAGE requires ratePercent and does not allow fixedAmount");
            }
            if (request.ratePercent().signum() <= 0 || request.ratePercent().scale() > 4
                    || request.ratePercent().precision() - request.ratePercent().scale() > 5) {
                throw new InvalidCommercialChargeConfigurationException(
                        "ratePercent must be greater than zero and within supported precision");
            }
            return new Values(request.ratePercent().setScale(4), null);
        }
        if (request.fixedAmount() == null || request.ratePercent() != null) {
            throw new InvalidCommercialChargeConfigurationException(
                        "FIXED requires fixedAmount and does not allow ratePercent");
        }
        if (request.fixedAmount().signum() <= 0) {
            throw new InvalidCommercialChargeConfigurationException("fixedAmount must be greater than zero");
        }
        return new Values(null, CommercialChargeCalculationService.money(request.fixedAmount()));
    }

    private static void validateApplicability(CreateCommercialChargeDefinitionRequest request) {
        boolean compatible = (request.transactionType() == CommercialTransactionType.SALE
                && request.baseType() == CommercialBaseType.SALE_SUBTOTAL)
                || (request.transactionType() == CommercialTransactionType.GOODS_RECEIPT
                && request.baseType() == CommercialBaseType.PURCHASE_SUBTOTAL);
        if (!compatible) {
            throw new InvalidCommercialChargeConfigurationException(
                    "Commercial transaction type and calculation base are incompatible");
        }
        validateDateRange(request.effectiveFrom(), request.effectiveTo());
    }

    private static void validateDateRange(LocalDate effectiveFrom, LocalDate effectiveTo) {
        if (effectiveTo != null && effectiveTo.isBefore(effectiveFrom))
            throw new InvalidCommercialChargeConfigurationException("effectiveTo must not be before effectiveFrom");
    }
    private static void requireModernDefinition(CommercialChargeDefinition definition) {
        if (definition.getTransactionType() == null || definition.getEffect() == null
                || definition.getBaseType() == null || definition.getAutoApply() == null
                || definition.getEffectiveFrom() == null)
            throw new InvalidCommercialChargeConfigurationException(
                    "Legacy commercial definitions without applicability cannot use this operation");
    }
    private void requireCurrentOrganization(CommercialChargeDefinition definition) {
        requireCurrentOrganization(definition.getOrganization().getId());
    }
    private void requireCurrentOrganization(UUID organizationId) {
        if (!currentUser.organizationId().equals(organizationId)) throw new AccessDeniedException("Access denied");
    }

    private static CommercialChargeDefinitionResponse toResponse(CommercialChargeDefinition definition) {
        return new CommercialChargeDefinitionResponse(definition.getId(), definition.getOrganization().getId(),
                definition.getCode(), definition.getName(), definition.getChargeType(),
                definition.getCalculationType(), definition.getRate(), definition.getFixedAmount(),
                definition.getTransactionType(), definition.getEffect(), definition.getBaseType(),
                definition.getAutoApply(), definition.getEffectiveFrom(), definition.getEffectiveTo(),
                definition.isActive(), definition.getCreatedAt(), definition.getUpdatedAt());
    }
    private static CommercialRuleOverlapResponse toOverlapResponse(CommercialChargeDefinition definition) {
        return new CommercialRuleOverlapResponse(definition.getId(), definition.getCode(), definition.getName(),
                definition.getTransactionType(), definition.getChargeType(), definition.getEffect(),
                definition.getBaseType(), definition.getAutoApply(), definition.getEffectiveFrom(),
                definition.getEffectiveTo(), definition.isActive());
    }
    private record Values(BigDecimal rate, BigDecimal fixedAmount) {}
}
