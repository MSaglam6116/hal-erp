package com.halerp.backend.platform.application;

import com.halerp.backend.shared.validation.InputRules;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.*;
import com.halerp.backend.organization.domain.*;
import com.halerp.backend.organization.persistence.*;
import com.halerp.backend.platform.api.dto.*;
import com.halerp.backend.product.application.OfficialCatalogMaterializationService;
import com.halerp.backend.shared.security.CurrentUser;
import com.halerp.backend.subscription.api.dto.*;
import com.halerp.backend.subscription.application.SubscriptionService;
import com.halerp.backend.user.application.UserService;
import com.halerp.backend.user.domain.*;
import com.halerp.backend.user.persistence.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class PlatformProvisioningService {
    private final OrganizationRepository organizations;
    private final CompanyRepository companies;
    private final BranchRepository branches;
    private final AppUserRepository users;
    private final UserBranchAccessRepository branchAccesses;
    private final PasswordEncoder passwordEncoder;
    private final SubscriptionService subscriptions;
    private final AuditService auditService;
    private final CurrentUser currentUser;
    private final OfficialCatalogMaterializationService officialCatalogMaterialization;

    public PlatformProvisioningService(OrganizationRepository organizations, CompanyRepository companies,
                                       BranchRepository branches, AppUserRepository users,
                                       UserBranchAccessRepository branchAccesses, PasswordEncoder passwordEncoder,
                                       SubscriptionService subscriptions, AuditService auditService,
                                       CurrentUser currentUser,
                                       OfficialCatalogMaterializationService officialCatalogMaterialization) {
        this.organizations = organizations;
        this.companies = companies;
        this.branches = branches;
        this.users = users;
        this.branchAccesses = branchAccesses;
        this.passwordEncoder = passwordEncoder;
        this.subscriptions = subscriptions;
        this.auditService = auditService;
        this.currentUser = currentUser;
        this.officialCatalogMaterialization = officialCatalogMaterialization;
    }

    @Transactional
    public PlatformProvisioningResponse provision(PlatformProvisioningRequest request) {
        if (!currentUser.isPlatformAdmin()) throw new AccessDeniedException("Access denied");
        String organizationCode = code(request.organizationCode());
        String branchCode = code(request.branchCode());
        String adminUsername = UserService.normalize(request.adminUsername());
        UserService.validatePassword(request.adminPassword());
        if (organizations.existsByCode(organizationCode)) {
            throw new PlatformProvisioningConflictException("Organization code already exists: " + organizationCode);
        }
        try {
            Organization organization = organizations.saveAndFlush(new Organization(
                    request.organizationName().trim(), organizationCode));
            Company company = companies.saveAndFlush(new Company(organization, request.companyName().trim(),
                    text(request.companyLegalName()), text(request.companyTaxNumber()),
                    text(request.companyTaxOffice()), InputRules.normalizePhone(request.companyPhone()), InputRules.normalizeEmail(request.companyEmail())));
            Branch branch = branches.saveAndFlush(new Branch(company, request.branchName().trim(), branchCode,
                    request.branchCity().trim(), text(request.branchDistrict()), text(request.branchAddress()),
                    InputRules.normalizePhone(request.branchPhone())));
            AppUser admin = users.saveAndFlush(new AppUser(organization, adminUsername, InputRules.normalizeEmail(request.adminEmail()),
                    passwordEncoder.encode(request.adminPassword()), request.adminFirstName().trim(),
                    request.adminLastName().trim(), Set.of(UserRole.ORG_ADMIN)));
            branchAccesses.saveAndFlush(new UserBranchAccess(admin, branch));
            officialCatalogMaterialization.materialize(organization.getId());
            SubscriptionResponse subscription = subscriptions.createForOrganization(organization,
                    new CreateSubscriptionRequest(request.subscriptionProductId(), request.subscriptionStartsAt()));
            auditService.recordPlatform(organization.getId(), AuditEntityType.ORGANIZATION, organization.getId(),
                    AuditAction.PROVISION, Map.of("code", organizationCode, "type", "PLATFORM_PROVISIONING"));
            auditService.recordPlatform(organization.getId(), AuditEntityType.USER, admin.getId(),
                    AuditAction.CREATE, Map.of("username", adminUsername, "type", "FIRST_ORG_ADMIN"));
            return new PlatformProvisioningResponse(organization.getId(), company.getId(), branch.getId(),
                    admin.getId(), subscription);
        } catch (DataIntegrityViolationException exception) {
            throw new PlatformProvisioningConflictException("Organization provisioning conflicts with existing data");
        }
    }

    private static String code(String value) { return value.trim().toUpperCase(Locale.ROOT); }
    private static String text(String value) { return value == null || value.isBlank() ? null : value.trim(); }
}
