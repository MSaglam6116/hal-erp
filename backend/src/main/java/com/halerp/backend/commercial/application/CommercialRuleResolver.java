package com.halerp.backend.commercial.application;

import com.halerp.backend.commercial.domain.*;
import com.halerp.backend.commercial.persistence.CommercialChargeDefinitionRepository;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.*;

@Component
public class CommercialRuleResolver {
    private final CommercialChargeDefinitionRepository definitionRepository;
    private final ManualCommercialRuleService manualRuleService;
    public CommercialRuleResolver(CommercialChargeDefinitionRepository definitionRepository,
                                  ManualCommercialRuleService manualRuleService) {
        this.definitionRepository = definitionRepository;
        this.manualRuleService = manualRuleService;
    }
    public List<CommercialChargeDefinition> resolveAutomatic(
            UUID organizationId, CommercialTransactionType transactionType, LocalDate transactionDate) {
        return definitionRepository.findEffectiveAutomaticRules(organizationId, transactionType, transactionDate);
    }
    public List<CommercialChargeDefinition> resolveForCompletion(UUID organizationId,
            CommercialTransactionType transactionType,LocalDate transactionDate,Collection<UUID> selectedManualIds){
        Map<UUID,CommercialChargeDefinition> combined=new LinkedHashMap<>();
        resolveAutomatic(organizationId,transactionType,transactionDate).forEach(rule->combined.put(rule.getId(),rule));
        manualRuleService.resolveForCompletion(organizationId,transactionType,transactionDate,selectedManualIds)
                .forEach(rule->combined.put(rule.getId(),rule));
        return List.copyOf(combined.values());
    }
    public List<CommercialChargeDefinition> resolveForPreview(UUID organizationId,
            CommercialTransactionType transactionType,LocalDate transactionDate,Collection<UUID> selectedManualIds){
        Map<UUID,CommercialChargeDefinition> combined=new LinkedHashMap<>();
        resolveAutomatic(organizationId,transactionType,transactionDate).forEach(rule->combined.put(rule.getId(),rule));
        manualRuleService.validateForDraft(organizationId,transactionType,transactionDate,selectedManualIds)
                .forEach(rule->combined.put(rule.getId(),rule));
        return List.copyOf(combined.values());
    }
}
