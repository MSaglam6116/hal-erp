package com.halerp.backend.p5;

import com.halerp.backend.audit.application.AuditQueryService;
import com.halerp.backend.auth.api.dto.LoginRequest;
import com.halerp.backend.auth.application.AuthService;
import com.halerp.backend.platform.api.dto.*;
import com.halerp.backend.platform.application.*;
import com.halerp.backend.platform.domain.*;
import com.halerp.backend.platform.persistence.*;
import com.halerp.backend.shared.security.*;
import com.halerp.backend.subscription.api.dto.*;
import com.halerp.backend.subscription.application.SubscriptionService;
import com.halerp.backend.subscription.persistence.OrganizationSubscriptionRepository;
import com.halerp.backend.user.persistence.AppUserRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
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
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@Transactional
class P51CatalogPostgresTests {
    @Autowired PlatformCatalogService catalog;
    @Autowired PlatformProvisioningService provisioning;
    @Autowired PlatformOrganizationService organizations;
    @Autowired PlatformDashboardService dashboard;
    @Autowired SubscriptionService subscriptions;
    @Autowired OrganizationSubscriptionRepository subscriptionRepository;
    @Autowired PlatformProductRepository products;
    @Autowired PlatformProductPriceRepository prices;
    @Autowired PlatformUserRepository platformUsers;
    @Autowired AppUserRepository users;
    @Autowired AuditQueryService audit;
    @Autowired AuthService auth;
    @Autowired PasswordEncoder encoder;
    @Autowired JdbcTemplate jdbc;
    @Autowired EntityManager entityManager;
    @Autowired WebApplicationContext context;
    @Autowired FilterChainProxy filters;
    private PlatformUser actor;
    private MockMvc mvc;
    private final String password = "P51TestPassword1";
    @BeforeEach void setup() {
        actor = platformUsers.saveAndFlush(new PlatformUser(("P51-" + UUID.randomUUID()).toUpperCase(Locale.ROOT), null, encoder.encode(password), "P51", "Admin"));
        authenticate(); mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(filters).build();
    }
    @AfterEach void clear() { SecurityContextHolder.clearContext(); }
    private void authenticate() {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                AuthenticatedUserPrincipal.platform(actor.getId(), actor.getUsername()), null, List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN"))));
    }
    private LocalDate today() { return LocalDate.now(PlatformCatalogService.BUSINESS_ZONE); }
    private PlatformProductResponse active() { return P51CatalogFixtures.create(catalog); }
    private PlatformProvisioningRequest request(UUID productId) {
        return new PlatformProvisioningRequest("P51-" + UUID.randomUUID(), "P51 Organization", "P51 Company", null,
                null, null, null, null, "MAIN", "First Branch", "Test City", null, null, null,
                "FIRST.ADMIN", null, password, "First", "Admin", productId, Instant.now().minusSeconds(60));
    }
    private PlatformPriceRequest price(String net, LocalDate from, LocalDate until) {
        return new PlatformPriceRequest(new BigDecimal(net), new BigDecimal("20"), "TRY", from, until);
    }

    @Test void persistentCreationDuplicateSkuAndCatalogAudit() {
        var p = active(); assertThat(catalog.list(true)).anyMatch(row -> row.id().equals(p.id()));
        assertThat(audit.searchPlatform(null, null, null, null, actor.getUsername(), 0, 100).getContent())
                .anySatisfy(event -> { assertThat(event.entityId()).isEqualTo(p.id()); assertThat(event.organizationId()).isNull(); });
        assertThatThrownBy(() -> catalog.create(new PlatformProductRequest(p.sku().toLowerCase(), "Duplicate", null, null, 12, 10, true, null)))
                .isInstanceOf(PlatformCatalogException.class).hasMessageContaining("SKU");
    }
    @Test void futurePricesPreserveCurrentPriceAndHistoricalAmounts() {
        var p = active(); var before = catalog.history(p.id()).getFirst();
        var next = catalog.addPrice(p.id(), price("200", today().plusDays(10), null));
        assertThat(catalog.history(p.id())).hasSize(2);
        assertThat(prices.findById(before.id()).orElseThrow().getNetAmount()).isEqualByComparingTo("100");
        assertThat(prices.findById(before.id()).orElseThrow().getValidUntil()).isEqualTo(today().plusDays(10));
        assertThat(catalog.list(false).stream().filter(row -> row.id().equals(p.id())).findFirst().orElseThrow().currentPrice().id()).isEqualTo(before.id());
        assertThat(prices.findEffective(List.of(p.id()), today().plusDays(10))).singleElement().extracting(PlatformProductPrice::getId).isEqualTo(next.id());
    }
    @Test void overlappingClosedPeriodsAreRejected() {
        var p = active(); catalog.addPrice(p.id(), price("200", today().plusDays(10), null));
        assertThatThrownBy(() -> catalog.addPrice(p.id(), price("300", today().plusDays(5), today().plusDays(12))))
                .isInstanceOf(PlatformCatalogException.class).hasMessageContaining("çakışıyor");
    }
    @Test void databaseRejectsOverlappingPricesEvenOutsideService() {
        var p = active();
        assertThatThrownBy(() -> jdbc.update("insert into platform_product_prices(id,product_id,net_amount,vat_rate,currency,valid_from,created_at) values(?,?,10,20,'TRY',?,now())",
                UUID.randomUUID(), p.id(), today().plusDays(1))).isInstanceOf(DataIntegrityViolationException.class);
    }
    @Test void databaseRejectsDestructivePriceChanges() {
        var p = active();
        assertThatThrownBy(() -> jdbc.update("update platform_product_prices set net_amount=999 where product_id=?", p.id()))
                .isInstanceOf(org.springframework.dao.DataAccessException.class);
    }
    @Test void provisioningRejectsInactiveProductBeforeCommercialAssignment() throws Exception {
        var p = active(); catalog.changeStatus(p.id(), PlatformProductStatus.INACTIVE); var request = request(p.id());
        String token = auth.login(new LoginRequest(null, actor.getUsername(), password)).accessToken();
        // The independent desktop smoke also checks the committed database for atomic rollback.
        String json = "{\"organizationCode\":\"" + request.organizationCode() + "\",\"organizationName\":\"Org\",\"companyName\":\"Company\",\"branchCode\":\"MAIN\",\"branchName\":\"Branch\",\"branchCity\":\"City\",\"adminUsername\":\"ADMIN\",\"adminPassword\":\"" + password + "\",\"adminFirstName\":\"First\",\"adminLastName\":\"Last\",\"subscriptionProductId\":\"" + p.id() + "\",\"subscriptionStartsAt\":\"" + request.subscriptionStartsAt() + "\"}";
        mvc.perform(post("/api/platform/organizations").header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON).content(json)).andExpect(status().isConflict());
        assertThat(products.findById(p.id()).orElseThrow().getFirstSoldAt()).isNull();
    }
    @Test void provisioningUsesEffectivePriceAndPreservesSnapshotsAndFirstSale() {
        var p = active(); catalog.addPrice(p.id(), price("900", today().plusDays(1), null));
        var request = request(p.id()); var result = provisioning.provision(request);
        var original = result.subscription();
        assertThat(original.agreedNetAmount()).isEqualByComparingTo("100"); assertThat(original.agreedVatRate()).isEqualByComparingTo("20");
        assertThat(original.endsAt()).isEqualTo(PlatformCatalogService.endAt(request.subscriptionStartsAt(), 1));
        assertThat(users.findById(result.adminUserId()).orElseThrow().getRoles()).containsExactly(com.halerp.backend.user.domain.UserRole.ORG_ADMIN);
        entityManager.flush(); var sold = products.findById(p.id()).orElseThrow().getFirstSoldAt();
        var latest = catalog.list(false).stream().filter(row -> row.id().equals(p.id())).findFirst().orElseThrow();
        catalog.update(p.id(), new PlatformProductRequest(p.sku(), "Renamed ERP", null, null, 1, 1, true, latest.version()));
        provisioning.provision(request(p.id())); entityManager.flush();
        assertThat(products.findById(p.id()).orElseThrow().getFirstSoldAt()).isEqualTo(sold);
        assertThat(subscriptions.findPlatform(result.organizationId()).productName()).isEqualTo("Test ERP");
        assertThat(subscriptions.findPlatform(result.organizationId()).agreedNetAmount()).isEqualByComparingTo("100");
        assertThat(subscriptions.history(result.organizationId())).singleElement().satisfies(event -> assertThat(event.getEventType()).isEqualTo("CREATED"));
    }
    @Test void productChangeExtensionSuspensionReactivationCancellationKeepHistory() {
        var first = active(); var result = provisioning.provision(request(first.id())); var originalEnd = result.subscription().endsAt();
        var second = active(); subscriptions.changeProduct(result.organizationId(), new ChangeSubscriptionProductRequest(second.id()));
        assertThat(subscriptions.findPlatform(result.organizationId()).endsAt()).isEqualTo(originalEnd);
        subscriptions.extend(result.organizationId(), new ExtendSubscriptionRequest(originalEnd.plusSeconds(86400)));
        subscriptions.suspend(result.organizationId()); subscriptions.reactivate(result.organizationId()); subscriptions.cancel(result.organizationId());
        var events = subscriptions.history(result.organizationId());
        assertThat(events).extracting(e -> e.getEventType()).containsExactlyInAnyOrder("CREATED", "PRODUCT_CHANGED", "EXTENDED", "SUSPENDED", "REACTIVATED", "CANCELLED");
        assertThat(events.stream().filter(e -> e.getEventType().equals("PRODUCT_CHANGED")).findFirst().orElseThrow().getPreviousState().get("productId").toString()).isEqualTo(first.id().toString());
    }
    @Test void archivePreservesSubscriptionAndPreventsNewSales() {
        var p = active(); var result = provisioning.provision(request(p.id())); catalog.changeStatus(p.id(), PlatformProductStatus.ARCHIVED);
        assertThat(subscriptions.findPlatform(result.organizationId()).usable()).isTrue();
        assertThat(subscriptions.findPlatform(result.organizationId()).productId()).isEqualTo(p.id());
        assertThatThrownBy(() -> catalog.assign(p.id())).isInstanceOf(PlatformCatalogException.class);
    }
    @Test void unusedDraftRemovalIsRecoverableAndSoldProductCannotBeRemoved() {
        var draft = catalog.create(new PlatformProductRequest("DRAFT-" + UUID.randomUUID(), "Draft", null, null, 1, 1, true, null));
        catalog.removeDraft(draft.id()); assertThat(products.findById(draft.id())).isPresent();
        assertThat(catalog.list(false)).noneMatch(row -> row.id().equals(draft.id()));
        var p = active(); provisioning.provision(request(p.id())); assertThatThrownBy(() -> catalog.removeDraft(p.id())).isInstanceOf(PlatformCatalogException.class);
    }
    @Test void unifiedLoginHttpAndPlatformCatalogAuthorizationAndDashboardUseRealBackend() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("{\"username\":\"" + actor.getUsername() + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.accountType").value("PLATFORM"));
        var platformToken = auth.login(new LoginRequest("", actor.getUsername(), password)).accessToken();
        authenticate(); var p = active(); var request = request(p.id()); var result = provisioning.provision(request);
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("{\"organizationCode\":\"" + request.organizationCode() + "\",\"username\":\"FIRST.ADMIN\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.accountType").value("ORGANIZATION"));
        var tenantToken = auth.login(new LoginRequest(request.organizationCode(), "FIRST.ADMIN", password)).accessToken();
        mvc.perform(get("/api/platform/products").header("Authorization", "Bearer " + tenantToken)).andExpect(status().isForbidden());
        mvc.perform(post("/api/platform/products").header("Authorization", "Bearer " + tenantToken).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/platform/products").header("Authorization", "Bearer " + platformToken)).andExpect(status().isOk());
        mvc.perform(get("/api/platform/dashboard").header("Authorization", "Bearer " + platformToken)).andExpect(status().isOk()).andExpect(jsonPath("$.activeSubscriptions").isNumber());
        mvc.perform(get("/api/platform/organizations/" + result.organizationId() + "/detail").header("Authorization", "Bearer " + platformToken)).andExpect(status().isOk()).andExpect(jsonPath("$.activeAdministrators").value(1));
        mvc.perform(get("/api/platform/audit-events").param("username", actor.getUsername()).param("action", "CREATE").header("Authorization", "Bearer " + platformToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content").isArray());
        mvc.perform(get("/api/dashboard").header("Authorization", "Bearer " + platformToken)).andExpect(status().isForbidden());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("{\"organizationCode\":\"MISSING\",\"username\":\"" + actor.getUsername() + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isUnauthorized());
    }
    @Test void subscriptionHistoryIsAppendOnlyAtDatabaseLevel() {
        var result = provisioning.provision(request(active().id())); entityManager.flush();
        assertThatThrownBy(() -> jdbc.update("delete from subscription_events where organization_id=?", result.organizationId()))
                .isInstanceOf(org.springframework.dao.DataAccessException.class);
    }

    @Test void firstSaleCannotBeRewrittenAtDatabaseLevel() {
        var p = active(); provisioning.provision(request(p.id())); entityManager.flush();
        assertThatThrownBy(() -> jdbc.update("update platform_products set first_sold_at=first_sold_at+interval '1 day' where id=?", p.id()))
                .isInstanceOf(org.springframework.dao.DataAccessException.class);
    }
}
