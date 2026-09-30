package com.halerp.backend.commercial.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.*;
import com.halerp.backend.commercial.api.CommercialChargeDefinitionController;
import com.halerp.backend.commercial.api.dto.*;
import com.halerp.backend.commercial.domain.*;
import com.halerp.backend.commercial.persistence.CommercialChargeDefinitionRepository;
import com.halerp.backend.customer.domain.*;
import com.halerp.backend.organization.domain.*;
import com.halerp.backend.organization.persistence.OrganizationRepository;
import com.halerp.backend.producer.domain.*;
import com.halerp.backend.receiving.domain.GoodsReceipt;
import com.halerp.backend.sale.domain.Sale;
import com.halerp.backend.shared.security.CurrentUser;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class CommercialRulesV2Tests {
    private final CommercialChargeDefinitionRepository definitions=mock(CommercialChargeDefinitionRepository.class);
    private final OrganizationRepository organizations=mock(OrganizationRepository.class); private final AuditService audit=mock(AuditService.class);
    private final CommercialRuleResolver resolver=mock(CommercialRuleResolver.class); private final CommercialChargeCalculationService calculator=new CommercialChargeCalculationService(); private final CurrentUser current=mock(CurrentUser.class);
    private final CommercialChargeDefinitionService service=new CommercialChargeDefinitionService(definitions,organizations,audit,resolver,calculator,current);

    @Test void cloneCreatesIndependentIdAndCopiesImmutableConfiguration(){Organization org=organization();CommercialChargeDefinition source=rule(org,"V1","2.0000",CommercialTransactionType.SALE,CommercialEffect.ADD,CommercialBaseType.SALE_SUBTOTAL,true,LocalDate.of(2026,1,1),null);when(current.organizationId()).thenReturn(org.getId());when(definitions.findById(source.getId())).thenReturn(Optional.of(source));when(definitions.saveAndFlush(any())).thenAnswer(invocation->{CommercialChargeDefinition value=invocation.getArgument(0);id(value);return value;});
        CommercialChargeDefinitionResponse clone=service.cloneDefinition(source.getId(),new CloneCommercialChargeDefinitionRequest(" v2 ","Version 2",LocalDate.of(2027,1,1),null,false));
        assertThat(clone.id()).isNotEqualTo(source.getId());assertThat(clone.code()).isEqualTo("V2");assertThat(clone.ratePercent()).isEqualByComparingTo("2.0000");assertThat(clone.transactionType()).isEqualTo(source.getTransactionType());assertThat(clone.active()).isFalse();assertThat(source.isActive()).isTrue();
        verify(audit).record(eq(org.getId()),isNull(),eq(AuditEntityType.COMMERCIAL_RULE),eq(clone.id()),eq(AuditAction.CREATE),argThat(metadata->"V1".equals(metadata.get("sourceCode"))));
    }
    @Test void expirationUsesLockValidatesRangeAndNoOpDoesNotAudit(){Organization org=organization();CommercialChargeDefinition source=rule(org,"V1","2.0000",CommercialTransactionType.SALE,CommercialEffect.ADD,CommercialBaseType.SALE_SUBTOTAL,true,LocalDate.of(2026,1,1),null);when(current.organizationId()).thenReturn(org.getId());when(definitions.findByIdForUpdate(source.getId())).thenReturn(Optional.of(source));when(definitions.saveAndFlush(source)).thenReturn(source);LocalDate end=LocalDate.of(2026,12,31);
        service.expire(source.getId(),end);assertThat(source.getEffectiveTo()).isEqualTo(end);verify(audit).record(eq(org.getId()),isNull(),eq(AuditEntityType.COMMERCIAL_RULE),eq(source.getId()),eq(AuditAction.UPDATE),argThat(metadata->metadata.toString().contains("effectiveTo")));
        clearInvocations(audit,definitions);when(definitions.findByIdForUpdate(source.getId())).thenReturn(Optional.of(source));service.expire(source.getId(),end);verify(definitions,never()).saveAndFlush(any());verifyNoInteractions(audit);
        assertThatThrownBy(()->service.expire(source.getId(),LocalDate.of(2025,12,31))).isInstanceOf(InvalidCommercialChargeConfigurationException.class);
    }
    @Test void previewReusesResolverAndCalculatorForAutomaticAndManualRulesWithoutPersistenceOrAudit(){Organization org=organization();CommercialChargeDefinition add=rule(org,"ADD2","2.0000",CommercialTransactionType.SALE,CommercialEffect.ADD,CommercialBaseType.SALE_SUBTOTAL,true,LocalDate.of(2026,1,1),null);CommercialChargeDefinition deduct=rule(org,"SUB1","1.0000",CommercialTransactionType.SALE,CommercialEffect.DEDUCT,CommercialBaseType.SALE_SUBTOTAL,false,LocalDate.of(2026,1,1),LocalDate.of(2026,12,31));when(current.organizationId()).thenReturn(org.getId());when(organizations.existsById(org.getId())).thenReturn(true);LocalDate date=LocalDate.of(2026,12,31);Set<UUID> selected=Set.of(deduct.getId());when(resolver.resolveForPreview(org.getId(),CommercialTransactionType.SALE,date,selected)).thenReturn(List.of(add,deduct));
        CommercialRulePreviewResponse result=service.preview(org.getId(),new CommercialRulePreviewRequest(CommercialTransactionType.SALE,date,new BigDecimal("1000"),selected));
        assertThat(result.matchingRules()).hasSize(2);assertThat(result.automaticCommercialAdjustment()).isEqualByComparingTo("20.00");assertThat(result.manualCommercialAdjustment()).isEqualByComparingTo("-10.00");assertThat(result.totalCommercialAdjustment()).isEqualByComparingTo("10.00");assertThat(result.calculatedTotal()).isEqualByComparingTo("1010.00");assertThat(result.matchingRules()).extracting(CommercialRulePreviewItemResponse::autoApply).containsExactly(true,false);verify(resolver).resolveForPreview(org.getId(),CommercialTransactionType.SALE,date,selected);verifyNoInteractions(audit);verify(definitions,never()).save(any());
    }
    @Test void overlapLookupUsesApplicabilityDimensionsAndInclusiveRanges(){Organization org=organization();LocalDate start=LocalDate.of(2026,1,1),end=LocalDate.of(2026,12,31);CommercialChargeDefinition source=rule(org,"V1","2",CommercialTransactionType.SALE,CommercialEffect.ADD,CommercialBaseType.SALE_SUBTOTAL,true,start,end);CommercialChargeDefinition boundary=rule(org,"V2","3",CommercialTransactionType.SALE,CommercialEffect.ADD,CommercialBaseType.SALE_SUBTOTAL,true,end,null);when(current.organizationId()).thenReturn(org.getId());when(definitions.findById(source.getId())).thenReturn(Optional.of(source));when(definitions.findOverlaps(org.getId(),source.getId(),source.getTransactionType(),source.getChargeType(),source.getEffect(),source.getBaseType(),true,start,end)).thenReturn(List.of(boundary));
        assertThat(service.findOverlaps(source.getId())).extracting(CommercialRuleOverlapResponse::code).containsExactly("V2");
    }
    @Test void previewBaseRangeMatchesTheSeventeenIntegerDigitMoneyDomain(){try(var factory=Validation.buildDefaultValidatorFactory()){var validator=factory.getValidator();LocalDate date=LocalDate.of(2026,1,1);assertThat(validator.validate(new CommercialRulePreviewRequest(CommercialTransactionType.SALE,date,new BigDecimal("1000000001.00"),Set.of()))).isEmpty();assertThat(validator.validate(new CommercialRulePreviewRequest(CommercialTransactionType.SALE,date,new BigDecimal("99999999999999999.99"),Set.of()))).isEmpty();assertThat(validator.validate(new CommercialRulePreviewRequest(CommercialTransactionType.SALE,date,new BigDecimal("100000000000000000.00"),Set.of()))).isNotEmpty();assertThat(validator.validate(new CommercialRulePreviewRequest(CommercialTransactionType.SALE,date,new BigDecimal("1.001"),Set.of()))).isNotEmpty();}}
    @Test void chargeSnapshotsRemainStableAfterSourceLifecycleChanges(){Organization org=organization();Company company=new Company(org,"Company",null,null,null,null,null);Branch branch=new Branch(company,"Branch","BR","City",null,null,null);Customer customer=new Customer(org,CustomerType.COMPANY,"Customer",null,"1",null,null,null,null,null,null);Producer producer=new Producer(org,ProducerType.COMPANY,"Producer",null,"2",null,null,null,null,null,null);CommercialChargeDefinition saleRule=rule(org,"SALE-V1","2",CommercialTransactionType.SALE,CommercialEffect.ADD,CommercialBaseType.SALE_SUBTOTAL,true,LocalDate.of(2026,1,1),null);CommercialChargeDefinition receiptRule=rule(org,"REC-V1","3",CommercialTransactionType.GOODS_RECEIPT,CommercialEffect.DEDUCT,CommercialBaseType.PURCHASE_SUBTOTAL,true,LocalDate.of(2026,1,1),null);SaleCharge saleSnapshot=new SaleCharge(new Sale(org,company,branch,customer,"S1",LocalDate.now(),null,new BigDecimal("100"),new BigDecimal("100")),saleRule,calculator.calculate(saleRule,new BigDecimal("100")));GoodsReceiptCharge receiptSnapshot=new GoodsReceiptCharge(new GoodsReceipt(org,company,branch,producer,"R1",LocalDate.now(),null),receiptRule,calculator.calculate(receiptRule,new BigDecimal("100")));
        saleRule.setActive(false);saleRule.expireOn(LocalDate.of(2026,1,31));receiptRule.setActive(false);receiptRule.expireOn(LocalDate.of(2026,1,31));
        assertThat(saleSnapshot.getChargeCode()).isEqualTo("SALE-V1");assertThat(saleSnapshot.getRate()).isEqualByComparingTo("2");assertThat(saleSnapshot.getSignedAmount()).isEqualByComparingTo("2.00");assertThat(receiptSnapshot.getChargeCode()).isEqualTo("REC-V1");assertThat(receiptSnapshot.getSignedAmount()).isEqualByComparingTo("-3.00");
    }
    @Test void lifecycleEndpointsKeepAdminPolicy() throws Exception {for(var signature:List.of(new Object[]{"cloneDefinition",CloneCommercialChargeDefinitionRequest.class},new Object[]{"expire",ExpireCommercialChargeDefinitionRequest.class},new Object[]{"findOverlaps",null})){String name=(String)signature[0];Class<?> request=(Class<?>)signature[1];var method=name.equals("findOverlaps")?CommercialChargeDefinitionController.class.getMethod(name,UUID.class):CommercialChargeDefinitionController.class.getMethod(name,UUID.class,request);String policy=method.getAnnotation(PreAuthorize.class).value();assertThat(policy).contains("ORG_ADMIN","MANAGER").doesNotContain("SALES","RECEIVING","CASHIER");}}
    private static CommercialChargeDefinition rule(Organization org,String code,String rate,CommercialTransactionType transaction,CommercialEffect effect,CommercialBaseType base,boolean auto,LocalDate from,LocalDate to){CommercialChargeDefinition value=new CommercialChargeDefinition(org,code,code,CommercialChargeType.COMMISSION,CommercialCalculationType.PERCENTAGE,new BigDecimal(rate),null,transaction,effect,base,auto,from,to);id(value);return value;}
    private static Organization organization(){Organization value=new Organization("Org","ORG");id(value);return value;}
    private static void id(Object value){ReflectionTestUtils.setField(value,"id",UUID.randomUUID());}
}
