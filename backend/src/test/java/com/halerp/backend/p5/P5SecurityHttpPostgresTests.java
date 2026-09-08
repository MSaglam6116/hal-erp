package com.halerp.backend.p5;

import com.halerp.backend.auth.api.dto.*;
import com.halerp.backend.auth.application.AuthService;
import com.halerp.backend.platform.api.dto.PlatformProvisioningRequest;
import com.halerp.backend.platform.application.PlatformOrganizationService;
import com.halerp.backend.platform.application.PlatformProvisioningService;
import com.halerp.backend.platform.domain.PlatformUser;
import com.halerp.backend.platform.persistence.PlatformUserRepository;
import com.halerp.backend.shared.security.AuthenticatedUserPrincipal;
import com.halerp.backend.subscription.api.dto.ExtendSubscriptionRequest;
import com.halerp.backend.subscription.application.SubscriptionService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@Transactional
class P5SecurityHttpPostgresTests {
    @Autowired WebApplicationContext context;
    @Autowired FilterChainProxy springSecurityFilterChain;
    @Autowired PlatformUserRepository platformUsers;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired AuthService authService;
    @Autowired PlatformProvisioningService provisioning;
    @Autowired PlatformOrganizationService platformOrganizations;
    @Autowired SubscriptionService subscriptions;
    @Autowired JdbcTemplate jdbc;
    @Autowired EntityManager entityManager;
    @Autowired com.halerp.backend.platform.application.PlatformCatalogService catalog;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(springSecurityFilterChain).build();
    }

    @AfterEach
    void clearSecurity() { SecurityContextHolder.clearContext(); }

    @Test
    void authenticatedPlatformBoundaryAndTenantSubscriptionEnforcementRemainSeparate() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String platformPassword = "PlatformPass1";
        PlatformUser platform = platformUsers.saveAndFlush(new PlatformUser("HTTP-PLATFORM-" + suffix, null,
                passwordEncoder.encode(platformPassword), "Platform", "Admin"));
        String platformToken = authService.platformLogin(new PlatformLoginRequest(platform.getUsername(), platformPassword))
                .accessToken();
        authenticatePlatform(platform);
        Instant now = Instant.now();
        PlatformProvisioningRequest request = new PlatformProvisioningRequest(
                "HTTP-ORG-" + suffix, "HTTP Organization " + suffix, "HTTP Company", null, null, null,
                null, null, "MAIN", "Main Branch", "Trabzon", null, null, null,
                "http-admin-" + suffix, null, "TenantPass1", "Tenant", "Admin", P51CatalogFixtures.create(catalog).id(),
                now.minusSeconds(60));
        var tenant = provisioning.provision(request);
        String tenantToken = authService.login(new LoginRequest(request.organizationCode(), request.adminUsername(),
                "TenantPass1")).accessToken();

        mvc.perform(get("/api/platform/organizations").header("Authorization", bearer(platformToken)))
                .andExpect(status().isOk());
        mvc.perform(get("/api/dashboard").param("branchId", tenant.branchId().toString())
                        .header("Authorization", bearer(platformToken)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/users").header("Authorization", bearer(platformToken)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/dashboard").param("branchId", tenant.branchId().toString())
                        .header("Authorization", bearer(tenantToken)))
                .andExpect(status().isOk());

        authenticatePlatform(platform);
        platformOrganizations.updateActive(tenant.organizationId(), false);
        platformOrganizations.updateActive(tenant.organizationId(), true);
        mvc.perform(get("/api/auth/me").header("Authorization", bearer(tenantToken)))
                .andExpect(status().isUnauthorized());
        tenantToken = authService.login(new LoginRequest(request.organizationCode(), request.adminUsername(),
                "TenantPass1")).accessToken();
        mvc.perform(get("/api/platform/organizations").header("Authorization", bearer(tenantToken)))
                .andExpect(status().isForbidden());

        authenticatePlatform(platform);
        subscriptions.suspend(tenant.organizationId());
        mvc.perform(get("/api/dashboard").param("branchId", tenant.branchId().toString())
                        .header("Authorization", bearer(tenantToken)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Organization subscription is not usable: SUSPENDED"));
        mvc.perform(get("/api/subscription/status").header("Authorization", bearer(tenantToken)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("SUSPENDED"));
        mvc.perform(get("/api/auth/me").header("Authorization", bearer(tenantToken)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.accountType").value("ORGANIZATION"));

        authenticatePlatform(platform);
        subscriptions.reactivate(tenant.organizationId());
        jdbc.update("update organization_subscriptions set ends_at=? where organization_id=?",
                Timestamp.from(Instant.now().minusSeconds(1)), tenant.organizationId());
        entityManager.clear();
        mvc.perform(get("/api/dashboard").param("branchId", tenant.branchId().toString())
                        .header("Authorization", bearer(tenantToken)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Organization subscription is not usable: EXPIRED"));
        mvc.perform(get("/api/subscription/status").header("Authorization", bearer(tenantToken)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("EXPIRED"));

        authenticatePlatform(platform);
        subscriptions.extend(tenant.organizationId(), new ExtendSubscriptionRequest(Instant.now().plusSeconds(86400)));
        subscriptions.cancel(tenant.organizationId());
        mvc.perform(get("/api/dashboard").param("branchId", tenant.branchId().toString())
                        .header("Authorization", bearer(tenantToken)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Organization subscription is not usable: CANCELLED"));

        authenticatePlatform(platform);
        authService.changePassword(new ChangePasswordRequest(platformPassword, "NewPlatformPass1"));
        mvc.perform(get("/api/platform/organizations").header("Authorization", bearer(platformToken)))
                .andExpect(status().isUnauthorized());
    }

    private static String bearer(String token) { return "Bearer " + token; }

    private static void authenticatePlatform(PlatformUser user) {
        var principal = AuthenticatedUserPrincipal.platform(user.getId(), user.getUsername());
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(principal, null,
                List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN"))));
    }
}
