package com.halerp.backend.dashboard.application;

import com.halerp.backend.dashboard.api.dto.DashboardResponse;
import com.halerp.backend.dashboard.api.dto.DashboardTrendResponse;
import com.halerp.backend.dashboard.persistence.DashboardTrendRepository;
import com.halerp.backend.financial.persistence.*;
import com.halerp.backend.inventory.persistence.*;
import com.halerp.backend.organization.application.BranchNotFoundException;
import com.halerp.backend.organization.domain.Branch;
import com.halerp.backend.organization.persistence.BranchRepository;
import com.halerp.backend.receiving.domain.GoodsReceiptStatus;
import com.halerp.backend.receiving.persistence.GoodsReceiptRepository;
import com.halerp.backend.sale.domain.SaleStatus;
import com.halerp.backend.sale.persistence.SaleRepository;
import com.halerp.backend.shared.security.CurrentUser;
import com.halerp.backend.user.domain.UserRole;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.time.LocalDate;
import com.halerp.backend.report.persistence.TransactionReportProjection;
import com.halerp.backend.financial.domain.FinancialMovementType;

@Service
public class DashboardQueryService {
    private final BranchRepository branchRepository;
    private final GoodsReceiptRepository receiptRepository;
    private final SaleRepository saleRepository;
    private final InventoryMovementRepository inventoryRepository;
    private final FinancialMovementRepository financialRepository;
    private final CurrentUser currentUser;
    private final DashboardTrendRepository trendRepository;

    public DashboardQueryService(BranchRepository branchRepository, GoodsReceiptRepository receiptRepository,
            SaleRepository saleRepository, InventoryMovementRepository inventoryRepository,
            FinancialMovementRepository financialRepository, CurrentUser currentUser, DashboardTrendRepository trendRepository) {
        this.trendRepository = trendRepository;
        this.branchRepository = branchRepository;
        this.receiptRepository = receiptRepository;
        this.saleRepository = saleRepository;
        this.inventoryRepository = inventoryRepository;
        this.financialRepository = financialRepository;
        this.currentUser = currentUser;
    }

    @Transactional(readOnly = true)
    public DashboardResponse getDashboard(UUID branchId) {
        Branch branch = branchRepository.findById(branchId).orElseThrow(() -> new BranchNotFoundException(branchId));
        UUID organizationId = currentUser.organizationId();
        if (!branch.getCompany().getOrganization().getId().equals(organizationId)) {
            throw new AccessDeniedException("Access denied");
        }

        boolean administration = hasAny(UserRole.ORG_ADMIN, UserRole.MANAGER);
        Long receiptDrafts = administration || currentUser.hasRole(UserRole.RECEIVING)
                ? receiptRepository.countByBranchIdAndStatus(branchId, GoodsReceiptStatus.DRAFT) : null;
        Long saleDrafts = administration || currentUser.hasRole(UserRole.SALES)
                ? saleRepository.countByBranchIdAndStatus(branchId, SaleStatus.DRAFT) : null;

        DashboardResponse.InventorySummary inventory = null;
        if (administration || hasAny(UserRole.SALES, UserRole.RECEIVING)) {
            DashboardInventoryProjection row = inventoryRepository.summarizeDashboardByBranch(branchId);
            inventory = new DashboardResponse.InventorySummary(
                    row.getRowCount(), row.getPositiveRowCount(), row.getZeroRowCount());
        }

        BigDecimal customerTotal = null;
        Long customerCount = null;
        boolean organizationFinancials = currentUser.hasRole(UserRole.ORG_ADMIN);
        if (organizationFinancials) {
            DashboardFinancialProjection row = financialRepository.summarizeCustomerDashboard(organizationId);
            customerTotal = money(row.getPositiveBalanceTotal());
            customerCount = row.getPositiveBalanceCount();
        }
        BigDecimal producerTotal = null;
        Long producerCount = null;
        if (organizationFinancials) {
            DashboardFinancialProjection row = financialRepository.summarizeProducerDashboard(organizationId);
            producerTotal = money(row.getPositiveBalanceTotal());
            producerCount = row.getPositiveBalanceCount();
        }
        DashboardResponse.FinancialSummary financials = customerTotal == null && producerTotal == null ? null
                : new DashboardResponse.FinancialSummary(customerTotal, customerCount, producerTotal, producerCount);
        LocalDate today = LocalDate.now(); Long todaySaleCount=null,todayReceiptCount=null; BigDecimal todaySaleTotal=null,todayReceiptTotal=null,collections=null,payments=null;
        if(administration||currentUser.hasRole(UserRole.SALES)){TransactionReportProjection row=saleRepository.summarizeCompleted(organizationId,branchId,today,today);todaySaleCount=row==null?0L:row.getTransactionCount();todaySaleTotal=money(row==null?null:row.getTotalAmount());}
        if(administration||currentUser.hasRole(UserRole.RECEIVING)){TransactionReportProjection row=receiptRepository.summarizeCompleted(organizationId,branchId,today,today);todayReceiptCount=row==null?0L:row.getTransactionCount();todayReceiptTotal=money(row==null?null:row.getTotalAmount());}
        if(organizationFinancials){BigDecimal collectionValue=financialRepository.summarizeEffectiveMovements(organizationId,java.util.List.of(FinancialMovementType.CUSTOMER_COLLECTION,FinancialMovementType.CUSTOMER_COLLECTION_REVERSAL),today,today);BigDecimal paymentValue=financialRepository.summarizeEffectiveMovements(organizationId,java.util.List.of(FinancialMovementType.PRODUCER_PAYMENT,FinancialMovementType.PRODUCER_PAYMENT_REVERSAL),today,today);collections=money(collectionValue==null?null:collectionValue.negate());payments=money(paymentValue==null?null:paymentValue.negate());}
        DashboardResponse.TodaySummary todaySummary=new DashboardResponse.TodaySummary(todaySaleCount,todaySaleTotal,todayReceiptCount,todayReceiptTotal,collections,payments);
        return new DashboardResponse(new DashboardResponse.BranchSummary(branch.getId(), branch.getCode(), branch.getName()),
                new DashboardResponse.OperationsSummary(receiptDrafts, saleDrafts), inventory, financials,todaySummary);
    }

    /** Daily totals for the last {@code days} days (7..90); each series follows the same visibility rules as the day cards. */
    @Transactional(readOnly = true)
    public DashboardTrendResponse getTrend(UUID branchId, int days) {
        Branch branch = branchRepository.findById(branchId).orElseThrow(() -> new BranchNotFoundException(branchId));
        UUID organizationId = currentUser.organizationId();
        if (!branch.getCompany().getOrganization().getId().equals(organizationId)) {
            throw new AccessDeniedException("Access denied");
        }
        int window = Math.min(Math.max(days, 7), 90);
        LocalDate to = LocalDate.now();
        LocalDate from = to.minusDays(window - 1L);
        boolean administration = hasAny(UserRole.ORG_ADMIN, UserRole.MANAGER);
        boolean sales = administration || currentUser.hasRole(UserRole.SALES);
        boolean receipts = administration || currentUser.hasRole(UserRole.RECEIVING);
        boolean financials = currentUser.hasRole(UserRole.ORG_ADMIN);
        Map<LocalDate, BigDecimal> saleTotals = sales ? trendRepository.dailySales(organizationId, branchId, from, to) : null;
        Map<LocalDate, BigDecimal> receiptTotals = receipts ? trendRepository.dailyReceipts(organizationId, branchId, from, to) : null;
        Map<LocalDate, BigDecimal> collections = financials ? trendRepository.dailyCollections(organizationId, from, to) : null;
        Map<LocalDate, BigDecimal> payments = financials ? trendRepository.dailyPayments(organizationId, from, to) : null;
        List<DashboardTrendResponse.Point> points = new ArrayList<>();
        for (LocalDate day = from; !day.isAfter(to); day = day.plusDays(1)) {
            points.add(new DashboardTrendResponse.Point(day, pick(saleTotals, day), pick(receiptTotals, day), pick(collections, day), pick(payments, day)));
        }
        List<DashboardTrendResponse.TopProduct> top = sales ? trendRepository.topProducts(organizationId, branchId, from, to, 5) : null;
        return new DashboardTrendResponse(from, to, window, points, top);
    }

    private static BigDecimal pick(Map<LocalDate, BigDecimal> series, LocalDate day) {
        if (series == null) return null;
        return series.getOrDefault(day, BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
    }

    private boolean hasAny(UserRole... roles) {
        for (UserRole role : roles) if (currentUser.hasRole(role)) return true;
        return false;
    }

    private static BigDecimal money(BigDecimal value) {
        return (value == null ? BigDecimal.ZERO : value).setScale(2, RoundingMode.UNNECESSARY);
    }
}
