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

import java.math.*;
import java.util.*;

@Service
public class CommercialChargeDefinitionService {
    private final CommercialChargeDefinitionRepository definitionRepository;
    private final OrganizationRepository organizationRepository;
    private final AuditService auditService;

    public CommercialChargeDefinitionService(CommercialChargeDefinitionRepository definitionRepository,
                                             OrganizationRepository organizationRepository,
                                             AuditService auditService) {
        this.definitionRepository = definitionRepository;
        this.organizationRepository = organizationRepository;
        this.auditService = auditService;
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
        CommercialChargeDefinition definition = getDefinition(id);
        boolean oldActive = definition.isActive();
        definition.setActive(active);
        CommercialChargeDefinition saved = definitionRepository.saveAndFlush(definition);
        auditService.record(saved.getOrganization().getId(), null, AuditEntityType.COMMERCIAL_RULE, saved.getId(),
                active ? AuditAction.ACTIVATE : AuditAction.DEACTIVATE,
                Map.of("fromActive", oldActive, "toActive", active, "code", saved.getCode()));
        return toResponse(saved);
    }

    private CommercialChargeDefinition getDefinition(UUID id) {
        return definitionRepository.findById(id)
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
        if (request.effectiveTo() != null && request.effectiveTo().isBefore(request.effectiveFrom())) {
            throw new InvalidCommercialChargeConfigurationException(
                    "effectiveTo must not be before effectiveFrom");
        }
    }

    private static CommercialChargeDefinitionResponse toResponse(CommercialChargeDefinition definition) {
        return new CommercialChargeDefinitionResponse(definition.getId(), definition.getOrganization().getId(),
                definition.getCode(), definition.getName(), definition.getChargeType(),
                definition.getCalculationType(), definition.getRate(), definition.getFixedAmount(),
                definition.getTransactionType(), definition.getEffect(), definition.getBaseType(),
                definition.getAutoApply(), definition.getEffectiveFrom(), definition.getEffectiveTo(),
                definition.isActive(), definition.getCreatedAt(), definition.getUpdatedAt());
    }
    private record Values(BigDecimal rate, BigDecimal fixedAmount) {}
}
