package com.halerp.backend.commercial.application;

import com.halerp.backend.commercial.domain.*;
import com.halerp.backend.commercial.persistence.CommercialChargeDefinitionRepository;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.*;

@Component
public class CommercialRuleResolver {
    private final CommercialChargeDefinitionRepository definitionRepository;
    public CommercialRuleResolver(CommercialChargeDefinitionRepository definitionRepository) {
        this.definitionRepository = definitionRepository;
    }
    public List<CommercialChargeDefinition> resolveAutomatic(
            UUID organizationId, CommercialTransactionType transactionType, LocalDate transactionDate) {
        return definitionRepository.findEffectiveAutomaticRules(organizationId, transactionType, transactionDate);
    }
}
