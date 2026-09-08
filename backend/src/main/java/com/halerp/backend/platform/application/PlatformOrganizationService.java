package com.halerp.backend.platform.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.AuditAction;
import com.halerp.backend.audit.domain.AuditEntityType;
import com.halerp.backend.organization.application.OrganizationNotFoundException;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.organization.persistence.BranchRepository;
import com.halerp.backend.organization.persistence.CompanyRepository;
import com.halerp.backend.organization.persistence.OrganizationRepository;
import com.halerp.backend.platform.api.dto.PlatformOrganizationResponse;
import com.halerp.backend.platform.api.dto.PlatformOrganizationDetailResponse;
import com.halerp.backend.shared.security.CurrentUser;
import com.halerp.backend.subscription.api.dto.SubscriptionResponse;
import com.halerp.backend.subscription.application.SubscriptionService;
import com.halerp.backend.user.persistence.AppUserRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class PlatformOrganizationService {
    private final OrganizationRepository organizations;
    private final BranchRepository branches;
    private final AppUserRepository users;
    private final SubscriptionService subscriptions;
    private final CurrentUser currentUser;
    private final AuditService auditService;
    private final CompanyRepository companies;

    public PlatformOrganizationService(OrganizationRepository organizations, BranchRepository branches,
                                       AppUserRepository users, SubscriptionService subscriptions,
                                       CurrentUser currentUser, AuditService auditService,
                                       CompanyRepository companies) {
        this.organizations = organizations;
        this.branches = branches;
        this.users = users;
        this.subscriptions = subscriptions;
        this.currentUser = currentUser;
        this.auditService = auditService;
        this.companies = companies;
    }

    @Transactional(readOnly = true)
    public List<PlatformOrganizationResponse> findAll() {
        requirePlatform();
        Map<UUID, Long> branchCounts = branches.countAllActiveByOrganization().stream().collect(Collectors.toMap(
                BranchRepository.OrganizationBranchCount::getOrganizationId,
                BranchRepository.OrganizationBranchCount::getCount));
        Map<UUID, Long> userCounts = users.countAllByOrganization().stream().collect(Collectors.toMap(
                AppUserRepository.OrganizationUserCount::getOrganizationId,
                AppUserRepository.OrganizationUserCount::getCount));
        Map<UUID, SubscriptionResponse> subscriptionByOrganization = subscriptions.findAllPlatform().stream()
                .collect(Collectors.toMap(SubscriptionResponse::organizationId, Function.identity()));
        return organizations.findAllByOrderByNameAsc().stream().map(organization -> response(organization,
                branchCounts.getOrDefault(organization.getId(), 0L),
                userCounts.getOrDefault(organization.getId(), 0L),
                subscriptionByOrganization.get(organization.getId()))).toList();
    }

    @Transactional(readOnly = true)
    public PlatformOrganizationResponse find(UUID id) {
        requirePlatform();
        Organization organization = organizations.findById(id).orElseThrow(() -> new OrganizationNotFoundException(id));
        return response(organization, branches.countActiveByOrganizationId(id), users.countByOrganizationId(id),
                subscriptions.findOptionalPlatform(id).orElse(null));
    }

    @Transactional
    public PlatformOrganizationResponse updateActive(UUID id, boolean active) {
        requirePlatform();
        Organization organization = organizations.findByIdForUpdate(id)
                .orElseThrow(() -> new OrganizationNotFoundException(id));
        boolean previous = organization.isActive();
        organization.setActive(active);
        organizations.saveAndFlush(organization);
        if (previous != active) users.invalidateOrganizationSessions(id);
        auditService.recordPlatform(id, AuditEntityType.ORGANIZATION, id,
                active ? AuditAction.ACTIVATE : AuditAction.DEACTIVATE,
                Map.of("fromActive", previous, "toActive", active, "code", organization.getCode()));
        return response(organization, branches.countActiveByOrganizationId(id), users.countByOrganizationId(id),
                subscriptions.findOptionalPlatform(id).orElse(null));
    }

    @Transactional(readOnly = true)
    public PlatformOrganizationDetailResponse detail(UUID id) {
        requirePlatform();
        var organization = find(id);
        var companyRows = companies.findAllByOrganizationIdOrderByNameAsc(id).stream().map(c ->
                new PlatformOrganizationDetailResponse.CompanySummary(c.getId(), c.getName(), c.getLegalName(), c.isActive())).toList();
        var branchRows = branches.findAllByCompanyOrganizationIdOrderByCompanyNameAscNameAsc(id).stream().map(b ->
                new PlatformOrganizationDetailResponse.BranchSummary(b.getId(), b.getCompany().getId(), b.getCode(), b.getName(), b.getCity(), b.isActive())).toList();
        return new PlatformOrganizationDetailResponse(organization, companyRows, branchRows,
                users.countActiveOrganizationAdmins(id));
    }

    private void requirePlatform() {
        if (!currentUser.isPlatformAdmin()) throw new AccessDeniedException("Access denied");
    }

    private static PlatformOrganizationResponse response(Organization organization, long branchCount,
                                                         long userCount, SubscriptionResponse subscription) {
        return new PlatformOrganizationResponse(organization.getId(), organization.getCode(), organization.getName(),
                organization.isActive(), branchCount, userCount, subscription,
                organization.getCreatedAt(), organization.getUpdatedAt());
    }
}
