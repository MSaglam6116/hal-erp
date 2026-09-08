package com.halerp.backend.p5;

import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.organization.persistence.OrganizationRepository;
import com.halerp.backend.platform.api.dto.PlatformProvisioningRequest;
import com.halerp.backend.platform.application.PlatformProvisioningService;
import com.halerp.backend.platform.domain.PlatformUser;
import com.halerp.backend.platform.persistence.PlatformUserRepository;
import com.halerp.backend.shared.security.AuthenticatedUserPrincipal;
import com.halerp.backend.subscription.api.dto.ExtendSubscriptionRequest;
import com.halerp.backend.subscription.application.SubscriptionService;
import com.halerp.backend.subscription.domain.OrganizationSubscription;
import com.halerp.backend.subscription.domain.SubscriptionAccessStatus;
import com.halerp.backend.subscription.persistence.OrganizationSubscriptionRepository;
import com.halerp.backend.user.application.UserService;
import com.halerp.backend.user.domain.*;
import com.halerp.backend.user.persistence.AppUserRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

@SpringBootTest
@Transactional
class P5PlatformPostgresTests {
    @Autowired PlatformUserRepository platformUsers;
    @Autowired PlatformProvisioningService provisioning;
    @Autowired SubscriptionService subscriptions;
    @Autowired OrganizationSubscriptionRepository subscriptionRepository;
    @Autowired OrganizationRepository organizations;
    @Autowired AppUserRepository users;
    @Autowired UserService userService;
    @Autowired JdbcTemplate jdbc;
    @Autowired EntityManager entityManager;
    @Autowired com.halerp.backend.platform.application.PlatformCatalogService catalog;

    @AfterEach
    void clearSecurity() { SecurityContextHolder.clearContext(); }

    @Test
    void provisioningPersistsFirstAdminSubscriptionLifecycleAndPlatformAudit() {
        PlatformUser platform = platformUser();
        authenticatePlatform(platform);
        Instant now = Instant.now();
        var result = provisioning.provision(request("PG-A-" + suffix(), "admin-a", now));

        AppUser admin = users.findById(result.adminUserId()).orElseThrow();
        assertThat(admin.getOrganization().getId()).isEqualTo(result.organizationId());
        assertThat(admin.getRoles()).containsExactly(UserRole.ORG_ADMIN);
        assertThat(admin.getPasswordHash()).doesNotContain("StrongPass1");
        assertThat(jdbc.queryForObject("select count(*) from user_branch_access where user_id=? and branch_id=?",
                Long.class, result.adminUserId(), result.branchId())).isEqualTo(1L);

        OrganizationSubscription persisted = subscriptionRepository.findByOrganizationId(result.organizationId()).orElseThrow();
        assertThat(persisted.getProductNameSnapshot()).isEqualTo("Test ERP");
        assertThat(persisted.accessStatusAt(persisted.getEndsAt())).isEqualTo(SubscriptionAccessStatus.EXPIRED);

        subscriptions.suspend(result.organizationId());
        subscriptions.reactivate(result.organizationId());
        subscriptions.extend(result.organizationId(), new ExtendSubscriptionRequest(persisted.getEndsAt().plusSeconds(172800)));
        subscriptions.cancel(result.organizationId());

        assertThat(subscriptions.findPlatform(result.organizationId()).status())
                .isEqualTo(SubscriptionAccessStatus.CANCELLED);
        entityManager.flush();
        assertThat(jdbc.queryForObject("select count(*) from audit_events where organization_id=? and actor_platform_user_id=?",
                Long.class, result.organizationId(), platform.getId())).isGreaterThanOrEqualTo(7L);
    }

    @Test
    void ordinaryAdminReadsOnlyOwnSubscriptionAndCannotUsePlatformOrCrossTenantUserMutation() {
        PlatformUser platform = platformUser();
        authenticatePlatform(platform);
        Instant now = Instant.now();
        var tenantA = provisioning.provision(request("PG-B-" + suffix(), "admin-b", now));
        var tenantB = provisioning.provision(request("PG-C-" + suffix(), "admin-c", now));
        AppUser adminA = users.findById(tenantA.adminUserId()).orElseThrow();
        authenticateOrganization(adminA, tenantA.organizationId());

        assertThat(subscriptions.current().organizationId()).isEqualTo(tenantA.organizationId());
        assertThatThrownBy(() -> subscriptions.findPlatform(tenantB.organizationId()))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> userService.updateActive(tenantB.adminUserId(), false))
                .isInstanceOf(AccessDeniedException.class);
        assertThat(users.findById(tenantB.adminUserId()).orElseThrow().isActive()).isTrue();
    }

    @Test
    void databasePreventsSecondCurrentSubscriptionForOrganization() {
        authenticatePlatform(platformUser());
        var assignment = catalog.assign(P51CatalogFixtures.create(catalog).id());
        Organization organization = organizations.saveAndFlush(new Organization("P5 Unique " + suffix(), "P5-U-" + suffix()));
        Instant now = Instant.now();
        subscriptionRepository.saveAndFlush(new OrganizationSubscription(
                organization, assignment.product(), assignment.price(), now.minusSeconds(1), now));

        assertThatThrownBy(() -> subscriptionRepository.saveAndFlush(new OrganizationSubscription(
                organization, assignment.product(), assignment.price(), now.minusSeconds(1), now)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void databasePreventsSuperAdminRoleOnOrganizationUser() {
        Organization organization = organizations.saveAndFlush(new Organization("P5 Role " + suffix(), "P5-R-" + suffix()));
        AppUser user = users.saveAndFlush(new AppUser(organization, "P5-USER-" + suffix(), null,
                "hash", "P5", "User", Set.of(UserRole.SALES)));

        assertThatThrownBy(() -> jdbc.update("insert into user_roles(user_id,role) values (?,'SUPER_ADMIN')", user.getId()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private PlatformUser platformUser() {
        PlatformUser user = platformUsers.saveAndFlush(new PlatformUser(
                "P5-PLATFORM-" + suffix(), null, "hash", "Platform", "Admin"));
        return user;
    }

    private PlatformProvisioningRequest request(String code, String username, Instant now) {
        return new PlatformProvisioningRequest(code, "P5 Organization " + code, "P5 Company", null,
                null, null, null, null, "MAIN", "Main Branch", "Trabzon", null, null, null,
                username, null, "StrongPass1", "First", "Admin", P51CatalogFixtures.create(catalog).id(),
                now.minusSeconds(60));
    }

    private static void authenticatePlatform(PlatformUser user) {
        var principal = AuthenticatedUserPrincipal.platform(user.getId(), user.getUsername());
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(principal, null,
                List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN"))));
    }

    private static void authenticateOrganization(AppUser user, UUID organizationId) {
        var principal = new AuthenticatedUserPrincipal(user.getId(), organizationId, user.getUsername(),
                Set.of(UserRole.ORG_ADMIN));
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(principal, null,
                List.of(new SimpleGrantedAuthority("ROLE_ORG_ADMIN"))));
    }

    private static String suffix() { return UUID.randomUUID().toString().substring(0, 8).toUpperCase(); }
}
