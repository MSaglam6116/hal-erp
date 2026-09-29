package com.halerp.backend.report.application;

import com.halerp.backend.financial.domain.FinancialMovementType;
import com.halerp.backend.financial.persistence.*;
import com.halerp.backend.organization.application.BranchNotFoundException;
import com.halerp.backend.organization.persistence.BranchRepository;
import com.halerp.backend.receiving.persistence.GoodsReceiptRepository;
import com.halerp.backend.report.api.dto.OperationalReportSummary;
import com.halerp.backend.report.persistence.TransactionReportProjection;
import com.halerp.backend.sale.persistence.SaleRepository;
import com.halerp.backend.shared.application.InvalidDateRangeException;
import com.halerp.backend.shared.security.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
public class OperationalReportService {
    private final SaleRepository sales; private final GoodsReceiptRepository receipts;
    private final FinancialMovementRepository movements; private final BranchRepository branches; private final CurrentUser current;
    public OperationalReportService(SaleRepository sales, GoodsReceiptRepository receipts, FinancialMovementRepository movements, BranchRepository branches, CurrentUser current){this.sales=sales;this.receipts=receipts;this.movements=movements;this.branches=branches;this.current=current;}
    @Transactional(readOnly=true)
    public OperationalReportSummary summary(UUID branchId,LocalDate from,LocalDate to){
        if(from!=null&&to!=null&&from.isAfter(to))throw new InvalidDateRangeException();
        var branch=branches.findById(branchId).orElseThrow(()->new BranchNotFoundException(branchId));
        UUID org=branch.getCompany().getOrganization().getId(); if(!org.equals(current.organizationId()))throw new org.springframework.security.access.AccessDeniedException("Access denied");
        TransactionReportProjection sale=sales.summarizeCompleted(org,branchId,from,to), receipt=receipts.summarizeCompleted(org,branchId,from,to);
        DashboardFinancialProjection customer=movements.summarizeCustomerDashboard(org), producer=movements.summarizeProducerDashboard(org);
        BigDecimal collections=movements.summarizeEffectiveCash(org,branchId,List.of(
                FinancialMovementType.CUSTOMER_COLLECTION.name(),
                FinancialMovementType.CUSTOMER_COLLECTION_REVERSAL.name()),from,to).negate();
        BigDecimal payments=movements.summarizeEffectiveCash(org,branchId,List.of(
                FinancialMovementType.PRODUCER_PAYMENT.name(),
                FinancialMovementType.PRODUCER_PAYMENT_REVERSAL.name()),from,to).negate();
        return new OperationalReportSummary(branchId,from,to,sale.getTransactionCount(),money(sale.getSubtotal()),money(sale.getChargeTotal()),money(sale.getTotalAmount()),receipt.getTransactionCount(),money(receipt.getSubtotal()),money(receipt.getChargeTotal()),money(receipt.getTotalAmount()),money(customer.getPositiveBalanceTotal()),customer.getPositiveBalanceCount(),money(producer.getPositiveBalanceTotal()),producer.getPositiveBalanceCount(),money(collections),money(payments),"TRY");
    }
    private static BigDecimal money(BigDecimal value){return (value==null?BigDecimal.ZERO:value).setScale(2);}
}
