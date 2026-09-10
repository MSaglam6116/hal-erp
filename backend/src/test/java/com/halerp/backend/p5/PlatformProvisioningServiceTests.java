package com.halerp.backend.p5;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.AuditAction;
import com.halerp.backend.audit.domain.AuditEntityType;
import com.halerp.backend.organization.domain.Branch;
import com.halerp.backend.organization.domain.Company;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.organization.persistence.BranchRepository;
import com.halerp.backend.organization.persistence.CompanyRepository;
import com.halerp.backend.organization.persistence.OrganizationRepository;
import com.halerp.backend.platform.api.dto.PlatformProvisioningRequest;
import com.halerp.backend.platform.application.PlatformProvisioningService;
import com.halerp.backend.product.application.OfficialCatalogMaterializationService;
import com.halerp.backend.shared.security.CurrentUser;
import com.halerp.backend.subscription.api.dto.CreateSubscriptionRequest;
import com.halerp.backend.subscription.api.dto.SubscriptionResponse;
import com.halerp.backend.subscription.application.SubscriptionService;
import com.halerp.backend.user.domain.AppUser;
import com.halerp.backend.user.domain.UserBranchAccess;
import com.halerp.backend.user.domain.UserRole;
import com.halerp.backend.user.persistence.AppUserRepository;
import com.halerp.backend.user.persistence.UserBranchAccessRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class PlatformProvisioningServiceTests {
    private final OrganizationRepository organizations = mock(OrganizationRepository.class);
    private final CompanyRepository companies = mock(CompanyRepository.class);
    private final BranchRepository branches = mock(BranchRepository.class);
    private final AppUserRepository users = mock(AppUserRepository.class);
    private final UserBranchAccessRepository branchAccesses = mock(UserBranchAccessRepository.class);
    private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
    private final SubscriptionService subscriptions = mock(SubscriptionService.class);
    private final AuditService audit = mock(AuditService.class);
    private final CurrentUser currentUser = mock(CurrentUser.class);
    private final OfficialCatalogMaterializationService officialCatalogMaterialization = mock(OfficialCatalogMaterializationService.class);
    private final PlatformProvisioningService service = new PlatformProvisioningService(organizations, companies,
            branches, users, branchAccesses, passwordEncoder, subscriptions, audit, currentUser,
            officialCatalogMaterialization);

    @Test
    void provisionsTenantWithFirstOrganizationAdministratorBranchSubscriptionAndAudits() {
        UUID organizationId = UUID.randomUUID();
        UUID companyId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();
        SubscriptionResponse subscription = mock(SubscriptionResponse.class);
        when(currentUser.isPlatformAdmin()).thenReturn(true);
        when(passwordEncoder.encode("StrongPass1")).thenReturn("bcrypt-hash");
        when(organizations.saveAndFlush(any(Organization.class)))
                .thenAnswer(invocation -> id(invocation.getArgument(0), organizationId));
        when(companies.saveAndFlush(any(Company.class)))
                .thenAnswer(invocation -> id(invocation.getArgument(0), companyId));
        when(branches.saveAndFlush(any(Branch.class)))
                .thenAnswer(invocation -> id(invocation.getArgument(0), branchId));
        when(users.saveAndFlush(any(AppUser.class)))
                .thenAnswer(invocation -> id(invocation.getArgument(0), adminId));
        when(branchAccesses.saveAndFlush(any(UserBranchAccess.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(subscriptions.createForOrganization(any(), any())).thenReturn(subscription);
        PlatformProvisioningRequest request = request();

        var response = service.provision(request);

        ArgumentCaptor<Organization> organization = ArgumentCaptor.forClass(Organization.class);
        ArgumentCaptor<Company> company = ArgumentCaptor.forClass(Company.class);
        ArgumentCaptor<Branch> branch = ArgumentCaptor.forClass(Branch.class);
        ArgumentCaptor<AppUser> admin = ArgumentCaptor.forClass(AppUser.class);
        ArgumentCaptor<UserBranchAccess> access = ArgumentCaptor.forClass(UserBranchAccess.class);
        ArgumentCaptor<CreateSubscriptionRequest> subscriptionRequest =
                ArgumentCaptor.forClass(CreateSubscriptionRequest.class);
        verify(organizations).saveAndFlush(organization.capture());
        verify(companies).saveAndFlush(company.capture());
        verify(branches).saveAndFlush(branch.capture());
        verify(users).saveAndFlush(admin.capture());
        verify(branchAccesses).saveAndFlush(access.capture());
        verify(officialCatalogMaterialization).materialize(organizationId);
        verify(subscriptions).createForOrganization(same(organization.getValue()), subscriptionRequest.capture());

        assertThat(organization.getValue().getCode()).isEqualTo("TENANT-01");
        assertThat(organization.getValue().getName()).isEqualTo("Tenant Produce");
        assertThat(company.getValue().getOrganization()).isSameAs(organization.getValue());
        assertThat(company.getValue().getName()).isEqualTo("Tenant Company");
        assertThat(branch.getValue().getCompany()).isSameAs(company.getValue());
        assertThat(branch.getValue().getCode()).isEqualTo("TRB");
        assertThat(branch.getValue().getName()).isEqualTo("Trabzon Branch");
        assertThat(admin.getValue().getOrganization()).isSameAs(organization.getValue());
        assertThat(admin.getValue().getUsername()).isEqualTo("FIRST.ADMIN");
        assertThat(admin.getValue().getPasswordHash()).isEqualTo("bcrypt-hash").isNotEqualTo("StrongPass1");
        assertThat(admin.getValue().getRoles()).containsExactly(UserRole.ORG_ADMIN);
        assertThat(access.getValue().getUser()).isSameAs(admin.getValue());
        assertThat(access.getValue().getBranch()).isSameAs(branch.getValue());
        assertThat(subscriptionRequest.getValue().productId()).isEqualTo(request.subscriptionProductId());
        assertThat(subscriptionRequest.getValue().startsAt()).isEqualTo(request.subscriptionStartsAt());
        assertThat(response.organizationId()).isEqualTo(organizationId);
        assertThat(response.companyId()).isEqualTo(companyId);
        assertThat(response.branchId()).isEqualTo(branchId);
        assertThat(response.adminUserId()).isEqualTo(adminId);
        assertThat(response.subscription()).isSameAs(subscription);
        verify(passwordEncoder).encode("StrongPass1");
        verify(audit).recordPlatform(eq(organizationId), eq(AuditEntityType.ORGANIZATION), eq(organizationId),
                eq(AuditAction.PROVISION), argThat(metadata ->
                        "TENANT-01".equals(metadata.get("code"))
                                && "PLATFORM_PROVISIONING".equals(metadata.get("type"))));
        verify(audit).recordPlatform(eq(organizationId), eq(AuditEntityType.USER), eq(adminId),
                eq(AuditAction.CREATE), argThat(metadata ->
                        "FIRST.ADMIN".equals(metadata.get("username"))
                                && "FIRST_ORG_ADMIN".equals(metadata.get("type"))));
    }

    @Test
    void rejectsProvisioningByNonPlatformActorBeforeWrites() {
        when(currentUser.isPlatformAdmin()).thenReturn(false);

        assertThatThrownBy(() -> service.provision(request())).isInstanceOf(AccessDeniedException.class);

        verifyNoInteractions(organizations, companies, branches, users, branchAccesses, passwordEncoder,
                subscriptions, audit);
    }

    private static PlatformProvisioningRequest request() {
        return new PlatformProvisioningRequest(
                " tenant-01 ",
                " Tenant Produce ",
                " Tenant Company ",
                "Tenant Produce A.Ş.",
                "1234567890",
                "Ortahisar",
                "+90 462 000 00 00",
                "company@example.com",
                " trb ",
                " Trabzon Branch ",
                " Trabzon ",
                "Ortahisar",
                "Hal Kompleksi",
                "+90 462 111 11 11",
                " first.admin ",
                "admin@example.com",
                "StrongPass1",
                " First ",
                " Admin ",
                UUID.randomUUID(),
                Instant.parse("2026-01-01T00:00:00Z"));
    }

    private static <T> T id(T entity, UUID id) {
        ReflectionTestUtils.setField(entity, "id", id);
        return entity;
    }
}
