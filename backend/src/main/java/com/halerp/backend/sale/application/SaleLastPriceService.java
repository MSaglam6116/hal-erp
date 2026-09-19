package com.halerp.backend.sale.application;

import com.halerp.backend.organization.domain.Branch;
import com.halerp.backend.organization.persistence.BranchRepository;
import com.halerp.backend.sale.api.dto.LastPriceResponse;
import com.halerp.backend.sale.persistence.SaleRepository;
import com.halerp.backend.shared.security.CurrentUser;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.UUID;

/** Answers "what did this customer pay last time?" from completed sales of the given branch. */
@Service
public class SaleLastPriceService {
    static final int MAX_PRODUCTS = 50;

    private final SaleRepository sales;
    private final BranchRepository branches;
    private final CurrentUser currentUser;

    public SaleLastPriceService(SaleRepository sales, BranchRepository branches, CurrentUser currentUser) {
        this.sales = sales;
        this.branches = branches;
        this.currentUser = currentUser;
    }

    @Transactional(readOnly = true)
    public List<LastPriceResponse> lastPrices(UUID branchId, UUID customerId, Collection<UUID> productIds) {
        if (productIds == null || productIds.isEmpty()) return List.of();
        Branch branch = branches.findById(branchId).orElseThrow(() -> new AccessDeniedException("Access denied"));
        UUID organizationId = branch.getCompany().getOrganization().getId();
        if (!organizationId.equals(currentUser.organizationId())) throw new AccessDeniedException("Access denied");
        List<UUID> limited = new LinkedHashSet<>(productIds).stream().limit(MAX_PRODUCTS).toList();
        return sales.findLastPrices(organizationId, branchId, customerId, limited).stream()
                .map(row -> new LastPriceResponse(row.getProductId(), row.getUnit(), row.getUnitPrice(),
                        row.getSaleDate(), row.getSaleNumber()))
                .toList();
    }
}
