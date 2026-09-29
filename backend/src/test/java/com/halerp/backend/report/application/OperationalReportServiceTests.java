package com.halerp.backend.report.application;
import com.halerp.backend.financial.domain.FinancialMovementType;
import com.halerp.backend.financial.persistence.*;
import com.halerp.backend.organization.domain.*;
import com.halerp.backend.organization.persistence.BranchRepository;
import com.halerp.backend.receiving.persistence.GoodsReceiptRepository;
import com.halerp.backend.report.persistence.TransactionReportProjection;
import com.halerp.backend.sale.persistence.SaleRepository;
import com.halerp.backend.shared.security.CurrentUser;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;import java.time.LocalDate;import java.util.*;
import static org.assertj.core.api.Assertions.*;import static org.mockito.Mockito.*;
class OperationalReportServiceTests{
 @Test void mapsDatabaseAggregatesWithoutClientCalculation(){
  var sales=mock(SaleRepository.class);var receipts=mock(GoodsReceiptRepository.class);var movements=mock(FinancialMovementRepository.class);var branches=mock(BranchRepository.class);var current=mock(CurrentUser.class);UUID orgId=UUID.randomUUID(),branchId=UUID.randomUUID();Branch branch=mock(Branch.class);Company company=mock(Company.class);Organization org=mock(Organization.class);when(branch.getCompany()).thenReturn(company);when(company.getOrganization()).thenReturn(org);when(org.getId()).thenReturn(orgId);when(branches.findById(branchId)).thenReturn(Optional.of(branch));when(current.organizationId()).thenReturn(orgId);
  var s=tx(2,"100","5","105");var r=tx(1,"50","-2","48");when(sales.summarizeCompleted(orgId,branchId,null,null)).thenReturn(s);when(receipts.summarizeCompleted(orgId,branchId,null,null)).thenReturn(r);var c=balance("80",2);var p=balance("40",1);when(movements.summarizeCustomerDashboard(orgId)).thenReturn(c);when(movements.summarizeProducerDashboard(orgId)).thenReturn(p);when(movements.summarizeEffectiveCash(eq(orgId),eq(branchId),argThat(types->types.containsAll(List.of("CUSTOMER_COLLECTION","CUSTOMER_COLLECTION_REVERSAL"))),isNull(),isNull())).thenReturn(new BigDecimal("-20"));when(movements.summarizeEffectiveCash(eq(orgId),eq(branchId),argThat(types->types.containsAll(List.of("PRODUCER_PAYMENT","PRODUCER_PAYMENT_REVERSAL"))),isNull(),isNull())).thenReturn(new BigDecimal("-10"));
  var out=new OperationalReportService(sales,receipts,movements,branches,current).summary(branchId,null,null);assertThat(out.salesTotal()).isEqualByComparingTo("105.00");assertThat(out.producerPayableTotal()).isEqualByComparingTo("48.00");assertThat(out.collections()).isEqualByComparingTo("20.00");assertThat(out.producerPayments()).isEqualByComparingTo("10.00");
  verify(movements).summarizeEffectiveCash(eq(orgId),eq(branchId),eq(List.of("CUSTOMER_COLLECTION","CUSTOMER_COLLECTION_REVERSAL")),isNull(),isNull());verify(movements).summarizeEffectiveCash(eq(orgId),eq(branchId),eq(List.of("PRODUCER_PAYMENT","PRODUCER_PAYMENT_REVERSAL")),isNull(),isNull());
 }
 @Test void exactCashReversalsNetToZero(){
  var sales=mock(SaleRepository.class);var receipts=mock(GoodsReceiptRepository.class);var movements=mock(FinancialMovementRepository.class);var branches=mock(BranchRepository.class);var current=mock(CurrentUser.class);UUID orgId=UUID.randomUUID(),branchId=UUID.randomUUID();Branch branch=mock(Branch.class);Company company=mock(Company.class);Organization org=mock(Organization.class);var emptyTransactions=tx(0,"0","0","0");var emptyBalance=balance("0",0);when(branch.getCompany()).thenReturn(company);when(company.getOrganization()).thenReturn(org);when(org.getId()).thenReturn(orgId);when(branches.findById(branchId)).thenReturn(Optional.of(branch));when(current.organizationId()).thenReturn(orgId);when(sales.summarizeCompleted(any(),any(),any(),any())).thenReturn(emptyTransactions);when(receipts.summarizeCompleted(any(),any(),any(),any())).thenReturn(emptyTransactions);when(movements.summarizeCustomerDashboard(orgId)).thenReturn(emptyBalance);when(movements.summarizeProducerDashboard(orgId)).thenReturn(emptyBalance);when(movements.summarizeEffectiveCash(eq(orgId),eq(branchId),anyCollection(),isNull(),isNull())).thenReturn(BigDecimal.ZERO);
  var out=new OperationalReportService(sales,receipts,movements,branches,current).summary(branchId,null,null);assertThat(out.collections()).isEqualByComparingTo("0.00");assertThat(out.producerPayments()).isEqualByComparingTo("0.00");
 }
 private static TransactionReportProjection tx(long count,String sub,String charge,String total){var p=mock(TransactionReportProjection.class);when(p.getTransactionCount()).thenReturn(count);when(p.getSubtotal()).thenReturn(new BigDecimal(sub));when(p.getChargeTotal()).thenReturn(new BigDecimal(charge));when(p.getTotalAmount()).thenReturn(new BigDecimal(total));return p;}
 private static DashboardFinancialProjection balance(String total,long count){var p=mock(DashboardFinancialProjection.class);when(p.getPositiveBalanceTotal()).thenReturn(new BigDecimal(total));when(p.getPositiveBalanceCount()).thenReturn(count);return p;}
}
