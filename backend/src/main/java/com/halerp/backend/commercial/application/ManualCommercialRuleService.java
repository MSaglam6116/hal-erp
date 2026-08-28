package com.halerp.backend.commercial.application;

import com.halerp.backend.commercial.api.dto.*;
import com.halerp.backend.commercial.domain.*;
import com.halerp.backend.commercial.persistence.*;
import com.halerp.backend.receiving.domain.GoodsReceipt;
import com.halerp.backend.sale.domain.Sale;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ManualCommercialRuleService {
    private final CommercialChargeDefinitionRepository definitions;
    private final SaleSelectedCommercialRuleRepository saleSelections;
    private final GoodsReceiptSelectedCommercialRuleRepository receiptSelections;
    public ManualCommercialRuleService(CommercialChargeDefinitionRepository definitions,
            SaleSelectedCommercialRuleRepository saleSelections,
            GoodsReceiptSelectedCommercialRuleRepository receiptSelections){
        this.definitions=definitions;this.saleSelections=saleSelections;this.receiptSelections=receiptSelections;
    }

    public List<SelectableManualCommercialRuleResponse> selectable(UUID organizationId,
            CommercialTransactionType transactionType,LocalDate transactionDate){
        return definitions.findSelectableManualRules(organizationId,transactionType,transactionDate).stream()
                .map(ManualCommercialRuleService::selectableResponse).toList();
    }
    public List<CommercialChargeDefinition> validateForDraft(UUID organizationId,
            CommercialTransactionType transactionType,LocalDate transactionDate,Collection<UUID> requestedIds){
        Set<UUID> ids=normalize(requestedIds);if(ids.isEmpty())return List.of();
        Map<UUID,CommercialChargeDefinition> loaded=definitions.findAllById(ids).stream()
                .collect(Collectors.toMap(CommercialChargeDefinition::getId,Function.identity()));
        return ids.stream().sorted(Comparator.comparing(UUID::toString)).map(id->{
            CommercialChargeDefinition rule=loaded.get(id);
            if(rule==null)throw new CommercialChargeDefinitionNotFoundException(id);
            validate(rule,organizationId,transactionType,transactionDate,false);return rule;
        }).toList();
    }
    public List<CommercialChargeDefinition> resolveForCompletion(UUID organizationId,
            CommercialTransactionType transactionType,LocalDate transactionDate,Collection<UUID> selectedIds){
        Set<UUID> ids=normalize(selectedIds);if(ids.isEmpty())return List.of();
        List<CommercialChargeDefinition> rules=definitions.findAllByIdForCompletion(ids);
        if(rules.size()!=ids.size())throw invalidAtCompletion();
        for(CommercialChargeDefinition rule:rules)validate(rule,organizationId,transactionType,transactionDate,true);
        return rules;
    }
    public void replaceSaleSelections(Sale sale,Collection<UUID> ids){
        List<CommercialChargeDefinition> rules=validateForDraft(sale.getOrganization().getId(),
                CommercialTransactionType.SALE,sale.getSaleDate(),ids);
        saleSelections.deleteAllBySaleId(sale.getId());
        if(!rules.isEmpty())saleSelections.saveAll(rules.stream().map(rule->new SaleSelectedCommercialRule(sale,rule)).toList());
    }
    public void replaceReceiptSelections(GoodsReceipt receipt,Collection<UUID> ids){
        List<CommercialChargeDefinition> rules=validateForDraft(receipt.getOrganization().getId(),
                CommercialTransactionType.GOODS_RECEIPT,receipt.getReceiptDate(),ids);
        receiptSelections.deleteAllByGoodsReceiptId(receipt.getId());
        if(!rules.isEmpty())receiptSelections.saveAll(rules.stream().map(rule->new GoodsReceiptSelectedCommercialRule(receipt,rule)).toList());
    }
    public Set<UUID> saleSelectionIds(UUID saleId){return saleSelections.findAllBySaleIdIn(List.of(saleId)).stream().map(x->x.getCommercialRule().getId()).collect(Collectors.toCollection(LinkedHashSet::new));}
    public Set<UUID> receiptSelectionIds(UUID receiptId){return receiptSelections.findAllByGoodsReceiptIdIn(List.of(receiptId)).stream().map(x->x.getCommercialRule().getId()).collect(Collectors.toCollection(LinkedHashSet::new));}
    public Map<UUID,List<SelectedManualCommercialRuleResponse>> saleSummaries(List<Sale> sales){
        if(sales.isEmpty())return Map.of();Map<UUID,LocalDate> dates=sales.stream().collect(Collectors.toMap(Sale::getId,Sale::getSaleDate));
        return saleSelections.findAllBySaleIdIn(dates.keySet()).stream().collect(Collectors.groupingBy(x->x.getSale().getId(),
                Collectors.mapping(x->summary(x.getCommercialRule(),CommercialTransactionType.SALE,dates.get(x.getSale().getId())),Collectors.toList())));
    }
    public Map<UUID,List<SelectedManualCommercialRuleResponse>> receiptSummaries(List<GoodsReceipt> receipts){
        if(receipts.isEmpty())return Map.of();Map<UUID,LocalDate> dates=receipts.stream().collect(Collectors.toMap(GoodsReceipt::getId,GoodsReceipt::getReceiptDate));
        return receiptSelections.findAllByGoodsReceiptIdIn(dates.keySet()).stream().collect(Collectors.groupingBy(x->x.getGoodsReceipt().getId(),
                Collectors.mapping(x->summary(x.getCommercialRule(),CommercialTransactionType.GOODS_RECEIPT,dates.get(x.getGoodsReceipt().getId())),Collectors.toList())));
    }
    private static void validate(CommercialChargeDefinition rule,UUID organizationId,
            CommercialTransactionType type,LocalDate date,boolean completion){
        if(!rule.getOrganization().getId().equals(organizationId))throw new AccessDeniedException("Access denied");
        String reason=invalidReason(rule,type,date);if(reason!=null){if(completion)throw invalidAtCompletion();throw new InvalidManualCommercialRuleSelectionException(reason);}
    }
    private static String invalidReason(CommercialChargeDefinition rule,CommercialTransactionType type,LocalDate date){
        if(rule.getTransactionType()==null||rule.getEffect()==null||rule.getBaseType()==null||rule.getAutoApply()==null||rule.getEffectiveFrom()==null)return "Seçili ticari kural kullanılamayan eski bir tanımdır.";
        if(rule.getTransactionType()!=type)return "Seçili ticari kural bu işlem türüyle uyumlu değil.";
        if(Boolean.TRUE.equals(rule.getAutoApply()))return "Otomatik ticari kurallar manuel olarak seçilemez.";
        if(!rule.isActive())return "Seçili ticari kural artık aktif değil.";
        if(date.isBefore(rule.getEffectiveFrom())||(rule.getEffectiveTo()!=null&&date.isAfter(rule.getEffectiveTo())))return "Seçili ticari kural işlem tarihi için geçerli değil.";
        return null;
    }
    private static InvalidManualCommercialRuleSelectionException invalidAtCompletion(){return new InvalidManualCommercialRuleSelectionException("Seçili ticari kurallardan biri artık bu işlem için geçerli değil. Taslağı kontrol edip yeniden kaydedin.");}
    private static Set<UUID> normalize(Collection<UUID> ids){return ids==null?Set.of():new LinkedHashSet<>(ids);}
    private static SelectedManualCommercialRuleResponse summary(CommercialChargeDefinition rule,CommercialTransactionType type,LocalDate date){String reason=invalidReason(rule,type,date);return new SelectedManualCommercialRuleResponse(rule.getId(),rule.getCode(),rule.getName(),rule.getChargeType(),rule.getCalculationType(),rule.getEffect(),rule.getBaseType(),rule.getRate(),rule.getFixedAmount(),rule.getEffectiveFrom(),rule.getEffectiveTo(),rule.isActive(),reason==null,reason);}
    private static SelectableManualCommercialRuleResponse selectableResponse(CommercialChargeDefinition rule){return new SelectableManualCommercialRuleResponse(rule.getId(),rule.getCode(),rule.getName(),rule.getChargeType(),rule.getCalculationType(),rule.getEffect(),rule.getBaseType(),rule.getRate(),rule.getFixedAmount(),rule.getEffectiveFrom(),rule.getEffectiveTo(),rule.isActive());}
}
