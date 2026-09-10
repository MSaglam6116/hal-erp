package com.halerp.backend.subscription;

import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.organization.persistence.OrganizationRepository;
import com.halerp.backend.platform.api.dto.PlatformPriceRequest;
import com.halerp.backend.platform.api.dto.PlatformProductRequest;
import com.halerp.backend.platform.api.dto.PlatformProvisioningRequest;
import com.halerp.backend.platform.application.PlatformCatalogService;
import com.halerp.backend.platform.application.PlatformProvisioningService;
import com.halerp.backend.platform.domain.PlatformProduct;
import com.halerp.backend.platform.domain.PlatformProductPrice;
import com.halerp.backend.platform.domain.PlatformProductStatus;
import com.halerp.backend.platform.domain.PlatformUser;
import com.halerp.backend.platform.persistence.PlatformProductPriceRepository;
import com.halerp.backend.platform.persistence.PlatformProductRepository;
import com.halerp.backend.platform.persistence.PlatformUserRepository;
import com.halerp.backend.shared.security.AuthenticatedUserPrincipal;
import com.halerp.backend.subscription.application.SubscriptionService;
import com.halerp.backend.subscription.application.TenantSubscriptionQueryService;
import com.halerp.backend.subscription.domain.OrganizationSubscription;
import com.halerp.backend.subscription.domain.SubscriptionDurationUnit;
import com.halerp.backend.subscription.domain.SubscriptionPeriod;
import com.halerp.backend.subscription.persistence.OrganizationSubscriptionRepository;
import com.halerp.backend.user.domain.UserRole;
import jakarta.persistence.EntityManagerFactory;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Import(TenantSubscriptionPhase2PostgresTests.Phase2TestConfiguration.class)
class TenantSubscriptionPhase2PostgresTests {
    private static final Instant NOW = Instant.parse("2028-02-15T10:00:00Z");
    private static final LocalDate TODAY = LocalDate.of(2028, 2, 15);

    @Autowired TenantSubscriptionQueryService tenantQuery;
    @Autowired SubscriptionService subscriptionService;
    @Autowired PlatformCatalogService catalog;
    @Autowired PlatformProvisioningService provisioning;
    @Autowired PlatformProductRepository products;
    @Autowired PlatformProductPriceRepository prices;
    @Autowired PlatformUserRepository platformUsers;
    @Autowired OrganizationRepository organizations;
    @Autowired OrganizationSubscriptionRepository subscriptions;
    @Autowired EntityManagerFactory entityManagerFactory;
    @Autowired JdbcTemplate jdbc;
    @Autowired DataSource dataSource;

    @AfterEach
    void clearSecurity() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @Transactional
    void overviewSelectsOnlyTheAuthenticatedTenantAndOnlyActiveVisiblePackages() {
        PlatformUser actor = platformActor();
        ProductFixture priced = product(actor, "PRICED", "Fiyatlı Paket", 30,
                SubscriptionDurationUnit.DAYS, 10, true, PlatformProductStatus.ACTIVE, "100.00");
        ProductFixture noPrice = product(actor, "NO-PRICE", "Fiyatsız Paket", 1,
                SubscriptionDurationUnit.MONTHS, 20, true, PlatformProductStatus.ACTIVE, null);
        prices.saveAndFlush(new PlatformProductPrice(noPrice.product().getId(), new BigDecimal("150.00"),
                new BigDecimal("20.00"), "TRY", TODAY.plusDays(1), null, actor.getId(), NOW));
        ProductFixture expiredPrice = product(actor, "EXPIRED-PRICE", "Süresi Biten Fiyat", 1,
                SubscriptionDurationUnit.MONTHS, 25, true, PlatformProductStatus.ACTIVE, null);
        prices.saveAndFlush(new PlatformProductPrice(expiredPrice.product().getId(), new BigDecimal("175.00"),
                new BigDecimal("20.00"), "TRY", TODAY.minusDays(10), TODAY, actor.getId(), NOW));
        ProductFixture hidden = product(actor, "HIDDEN", "Gizli Paket", 1,
                SubscriptionDurationUnit.MONTHS, 30, false, PlatformProductStatus.ACTIVE, "200.00");
        ProductFixture draft = product(actor, "DRAFT", "Taslak Paket", 1,
                SubscriptionDurationUnit.MONTHS, 40, true, PlatformProductStatus.DRAFT, null);
        ProductFixture inactive = product(actor, "INACTIVE", "Pasif Paket", 1,
                SubscriptionDurationUnit.MONTHS, 50, true, PlatformProductStatus.INACTIVE, null);
        ProductFixture archived = product(actor, "ARCHIVED", "Arşiv Paket", 1,
                SubscriptionDurationUnit.MONTHS, 60, true, PlatformProductStatus.ARCHIVED, null);
        Organization tenantA = organization("TENANT-A");
        Organization tenantB = organization("TENANT-B");
        Instant startsAt = NOW.minusSeconds(86_400);
        subscriptions.saveAndFlush(new OrganizationSubscription(
                tenantA, priced.product(), priced.price(), startsAt, NOW));
        subscriptions.saveAndFlush(new OrganizationSubscription(
                tenantB, priced.product(), priced.price(), startsAt, NOW));

        authenticateTenant(tenantA.getId(), UserRole.ORG_ADMIN);
        var overview = tenantQuery.overview();

        assertThat(overview.currentSubscription()).isNotNull();
        assertThat(overview.currentSubscription().organizationId()).isEqualTo(tenantA.getId()).isNotEqualTo(tenantB.getId());
        assertThat(overview.currentSubscription().productId()).isEqualTo(priced.product().getId());
        assertThat(overview.currentSubscription().durationValue()).isEqualTo(30);
        assertThat(overview.currentSubscription().durationUnit()).isEqualTo(SubscriptionDurationUnit.DAYS);
        assertThat(overview.currentSubscription().agreedGrossAmount()).isEqualByComparingTo("120.00");
        assertThat(overview.currentSubscription().remainingDays()).isNotNegative();
        assertThat(overview.packages()).extracting(row -> row.id())
                .contains(priced.product().getId(), noPrice.product().getId(), expiredPrice.product().getId());
        var pricedResponse = overview.packages().stream()
                .filter(row -> row.id().equals(priced.product().getId())).findFirst().orElseThrow();
        assertThat(pricedResponse.currentPrice()).satisfies(price -> {
            assertThat(price.netAmount()).isEqualByComparingTo("100.00");
            assertThat(price.vatRate()).isEqualByComparingTo("20.00");
            assertThat(price.grossAmount()).isEqualByComparingTo("120.00");
            assertThat(price.validFrom()).isEqualTo(TODAY);
        });
        assertThat(overview.packages().stream().filter(row -> row.id().equals(noPrice.product().getId()))
                .findFirst().orElseThrow().currentPrice()).isNull();
        assertThat(overview.packages().stream().filter(row -> row.id().equals(expiredPrice.product().getId()))
                .findFirst().orElseThrow().currentPrice()).isNull();
        assertThat(overview.packages()).extracting(row -> row.id()).doesNotContain(
                hidden.product().getId(), draft.product().getId(), inactive.product().getId(), archived.product().getId());

        authenticateTenant(tenantA.getId(), UserRole.SALES);
        var recoveryStatus = subscriptionService.current();
        assertThat(recoveryStatus.productName()).isEqualTo(priced.product().getName());
        assertThat(recoveryStatus.priceId()).isNull();
        assertThat(recoveryStatus.agreedNetAmount()).isNull();
        assertThat(recoveryStatus.agreedVatRate()).isNull();
        assertThat(recoveryStatus.agreedGrossAmount()).isNull();
        assertThat(recoveryStatus.currency()).isNull();
    }

    @Test
    @Transactional
    void overviewAllowsOrganizationAdministratorsAndManagersButDeniesSales() {
        Organization tenant = organization("ROLE-TENANT");

        authenticateTenant(tenant.getId(), UserRole.ORG_ADMIN);
        assertThat(tenantQuery.overview().currentSubscription()).isNull();
        authenticateTenant(tenant.getId(), UserRole.MANAGER);
        assertThat(tenantQuery.overview().currentSubscription()).isNull();
        authenticateTenant(tenant.getId(), UserRole.SALES);
        assertThatThrownBy(() -> tenantQuery.overview()).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @Transactional
    void phase2PackageMutationsRemainRestrictedToSuperAdmin() {
        PlatformUser actor = platformActor();
        PlatformProductRequest request = new PlatformProductRequest(unique("DAY"), "Günlük Paket", null, null,
                45, SubscriptionDurationUnit.DAYS, 10, true, null);

        authenticateTenant(UUID.randomUUID(), UserRole.ORG_ADMIN);
        assertThatThrownBy(() -> catalog.create(request)).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> subscriptionService.cancel(UUID.randomUUID()))
                .isInstanceOf(AccessDeniedException.class);

        authenticatePlatform(actor);
        var created = catalog.create(request);
        assertThat(created.durationValue()).isEqualTo(45);
        assertThat(created.durationUnit()).isEqualTo(SubscriptionDurationUnit.DAYS);
    }

    @Test
    @Transactional
    void provisioningUsesDayAndMonthDurationsAndKeepsTheAgreedSnapshotHistorical() {
        PlatformUser actor = platformActor();
        authenticatePlatform(actor);
        ProductFixture monthly = product(actor, "MONTHLY", "Aylık Paket", 1,
                SubscriptionDurationUnit.MONTHS, 10, true, PlatformProductStatus.ACTIVE, "100.00");
        ProductFixture daily = product(actor, "DAILY", "İki Günlük Paket", 2,
                SubscriptionDurationUnit.DAYS, 20, true, PlatformProductStatus.ACTIVE, "80.00");
        Instant january31 = ZonedDateTime.of(2028, 1, 31, 13, 0, 0, 0,
                SubscriptionPeriod.BUSINESS_ZONE).toInstant();
        Instant february14 = ZonedDateTime.of(2028, 2, 14, 13, 0, 0, 0,
                SubscriptionPeriod.BUSINESS_ZONE).toInstant();

        var monthProvisioning = provisioning.provision(provisioningRequest(monthly.product().getId(), january31));
        var dayProvisioning = provisioning.provision(provisioningRequest(daily.product().getId(), february14));

        assertThat(monthProvisioning.subscription().endsAt()).isEqualTo(
                ZonedDateTime.of(2028, 2, 29, 13, 0, 0, 0, SubscriptionPeriod.BUSINESS_ZONE).toInstant());
        assertThat(monthProvisioning.subscription().durationValue()).isEqualTo(1);
        assertThat(monthProvisioning.subscription().durationUnit()).isEqualTo(SubscriptionDurationUnit.MONTHS);
        assertThat(monthProvisioning.subscription().durationMonths()).isEqualTo(1);
        assertThat(dayProvisioning.subscription().endsAt()).isEqualTo(
                ZonedDateTime.of(2028, 2, 16, 13, 0, 0, 0, SubscriptionPeriod.BUSINESS_ZONE).toInstant());
        assertThat(dayProvisioning.subscription().durationValue()).isEqualTo(2);
        assertThat(dayProvisioning.subscription().durationUnit()).isEqualTo(SubscriptionDurationUnit.DAYS);
        assertThat(dayProvisioning.subscription().durationMonths()).isNull();
        assertThat(monthProvisioning.subscription().agreedGrossAmount()).isEqualByComparingTo("120.00");
        assertThat(monthProvisioning.subscription().remainingDays()).isNotNegative();
        assertThat(dayProvisioning.subscription().remainingDays()).isNotNegative();

        PlatformProduct soldProduct = products.findById(monthly.product().getId()).orElseThrow();
        catalog.update(soldProduct.getId(), new PlatformProductRequest(soldProduct.getSku(), "Güncel Aylık Paket",
                null, null, soldProduct.getDurationValue(), soldProduct.getDurationUnit(), soldProduct.getSortOrder(),
                soldProduct.isVisible(), soldProduct.getVersion()));
        catalog.addPrice(soldProduct.getId(), new PlatformPriceRequest(new BigDecimal("250.00"),
                new BigDecimal("20.00"), "TRY", TODAY.plusDays(1), null));

        OrganizationSubscription historical = subscriptions.findByOrganizationId(
                monthProvisioning.organizationId()).orElseThrow();
        var historicalResponse = SubscriptionService.response(historical, NOW);
        assertThat(products.findById(soldProduct.getId()).orElseThrow().getName()).isEqualTo("Güncel Aylık Paket");
        assertThat(historicalResponse.productName()).isEqualTo("Aylık Paket");
        assertThat(historicalResponse.priceId()).isEqualTo(monthProvisioning.subscription().priceId());
        assertThat(historicalResponse.agreedNetAmount()).isEqualByComparingTo("100.00");
        assertThat(historicalResponse.durationValue()).isEqualTo(1);
        assertThat(historicalResponse.durationUnit()).isEqualTo(SubscriptionDurationUnit.MONTHS);
        assertThat(historicalResponse.endsAt()).isEqualTo(monthProvisioning.subscription().endsAt());
        assertThat(SubscriptionService.response(historical, historical.getEndsAt().plusSeconds(1)).remainingDays()).isZero();
    }

    @Test
    void cleanV34MigratesOnceAndPassesHibernateValidation() throws Exception {
        String schema = "phase2_clean_" + UUID.randomUUID().toString().replace("-", "");
        assertThat(schema).matches("phase2_clean_[a-f0-9]{32}");
        try {
            Flyway clean = flyway(schema, "34");
            assertThat(clean.migrate().migrationsExecuted).isPositive();
            try (Connection connection = dataSource.getConnection(); PreparedStatement columns = connection.prepareStatement("""
                    select count(*) from information_schema.columns
                    where table_schema=? and ((table_name='platform_products' and column_name in ('duration_value','duration_unit'))
                        or (table_name='organization_subscriptions' and column_name in ('product_duration_value_snapshot','product_duration_unit_snapshot')))
                    """)) {
                columns.setString(1, schema);
                try (ResultSet rows = columns.executeQuery()) { rows.next(); assertThat(rows.getInt(1)).isEqualTo(4); }
            }
            assertThat(clean.info().current().getVersion().getVersion()).isEqualTo("34");
            assertThat(clean.migrate().migrationsExecuted).isZero();
            assertThat(String.valueOf(entityManagerFactory.getProperties().get("hibernate.hbm2ddl.auto")))
                    .isEqualTo("validate");
            try (var entityManager = entityManagerFactory.createEntityManager()) {
                assertThat(entityManager.createQuery("select count(product) from PlatformProduct product", Long.class)
                        .getSingleResult()).isNotNegative();
            }
        } finally {
            dropDisposableSchema(schema, "phase2_clean_[a-f0-9]{32}");
        }
    }

    @Test
    void v33ToV34PreservesMonthDurationsSubscriptionDatesAndSnapshotsAndIsRepeatable() throws Exception {
        String schema = "phase2_v33_" + UUID.randomUUID().toString().replace("-", "");
        assertThat(schema).matches("phase2_v33_[a-f0-9]{32}");
        UUID organizationId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        UUID priceId = UUID.randomUUID();
        UUID subscriptionId = UUID.randomUUID();
        Instant startsAt = Instant.parse("2027-01-31T10:15:00Z");
        Instant endsAt = Instant.parse("2028-01-31T10:15:00Z");
        try {
            flyway(schema, "33").migrate();
            insertV33Fixture(schema, organizationId, productId, priceId, subscriptionId, startsAt, endsAt);

            Flyway upgraded = flyway(schema, "34");
            assertThat(upgraded.migrate().migrationsExecuted).isEqualTo(1);
            try (Connection connection = dataSource.getConnection()) {
                connection.setAutoCommit(false);
                try (Statement statement = connection.createStatement()) {
                    statement.execute("SET LOCAL search_path TO " + schema);
                }
                try (PreparedStatement query = connection.prepareStatement("""
                        select p.duration_value,p.duration_unit,s.product_sku_snapshot,s.product_name_snapshot,
                               s.product_duration_value_snapshot,s.product_duration_unit_snapshot,s.price_id,
                               s.agreed_net_amount,s.agreed_vat_rate,s.currency,s.starts_at,s.ends_at
                        from platform_products p join organization_subscriptions s on s.product_id=p.id
                        where p.id=? and s.id=?
                        """)) {
                    query.setObject(1, productId);
                    query.setObject(2, subscriptionId);
                    try (ResultSet row = query.executeQuery()) {
                        assertThat(row.next()).isTrue();
                        assertThat(row.getInt("duration_value")).isEqualTo(12);
                        assertThat(row.getString("duration_unit")).isEqualTo("MONTHS");
                        assertThat(row.getString("product_sku_snapshot")).isEqualTo("LEGACY-12M");
                        assertThat(row.getString("product_name_snapshot")).isEqualTo("Legacy Twelve Month Package");
                        assertThat(row.getInt("product_duration_value_snapshot")).isEqualTo(12);
                        assertThat(row.getString("product_duration_unit_snapshot")).isEqualTo("MONTHS");
                        assertThat(row.getObject("price_id", UUID.class)).isEqualTo(priceId);
                        assertThat(row.getBigDecimal("agreed_net_amount")).isEqualByComparingTo("999.90");
                        assertThat(row.getBigDecimal("agreed_vat_rate")).isEqualByComparingTo("20.00");
                        assertThat(row.getString("currency")).isEqualTo("TRY");
                        assertThat(row.getTimestamp("starts_at").toInstant()).isEqualTo(startsAt);
                        assertThat(row.getTimestamp("ends_at").toInstant()).isEqualTo(endsAt);
                    }
                }
                connection.commit();
            }
            assertThat(upgraded.migrate().migrationsExecuted).isZero();
        } finally {
            dropDisposableSchema(schema, "phase2_v33_[a-f0-9]{32}");
        }
    }

    private void insertV33Fixture(String schema, UUID organizationId, UUID productId, UUID priceId,
                                  UUID subscriptionId, Instant startsAt, Instant endsAt) throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try (Statement statement = connection.createStatement()) {
                statement.execute("SET LOCAL search_path TO " + schema);
            }
            try (PreparedStatement insert = connection.prepareStatement("""
                    insert into organizations(id,name,code,active,created_at,updated_at)
                    values(?,?,?,true,?,?)
                    """)) {
                insert.setObject(1, organizationId);
                insert.setString(2, "Existing Phase 2 Tenant");
                insert.setString(3, "PHASE2-EXISTING");
                insert.setTimestamp(4, Timestamp.from(Instant.parse("2026-01-01T00:00:00Z")));
                insert.setTimestamp(5, Timestamp.from(Instant.parse("2026-01-02T00:00:00Z")));
                insert.executeUpdate();
            }
            try (PreparedStatement insert = connection.prepareStatement("""
                    insert into platform_products(id,sku,product_family,name,status,visible,sort_order,duration_months,
                                                  created_at,updated_at,version)
                    values(?,?,'HAL_ERP_SUBSCRIPTION',?,'ACTIVE',true,10,12,?,?,0)
                    """)) {
                insert.setObject(1, productId);
                insert.setString(2, "LEGACY-12M");
                insert.setString(3, "Legacy Twelve Month Package");
                insert.setTimestamp(4, Timestamp.from(Instant.parse("2026-01-01T00:00:00Z")));
                insert.setTimestamp(5, Timestamp.from(Instant.parse("2026-01-02T00:00:00Z")));
                insert.executeUpdate();
            }
            try (PreparedStatement insert = connection.prepareStatement("""
                    insert into platform_product_prices(id,product_id,net_amount,vat_rate,currency,valid_from,created_at)
                    values(?,?,999.90,20.00,'TRY',?,?)
                    """)) {
                insert.setObject(1, priceId);
                insert.setObject(2, productId);
                insert.setObject(3, LocalDate.of(2026, 1, 1));
                insert.setTimestamp(4, Timestamp.from(Instant.parse("2026-01-01T00:00:00Z")));
                insert.executeUpdate();
            }
            try (PreparedStatement insert = connection.prepareStatement("""
                    insert into organization_subscriptions(
                        id,organization_id,status,plan_code,product_id,product_sku_snapshot,product_name_snapshot,
                        product_duration_months_snapshot,price_id,agreed_net_amount,agreed_vat_rate,currency,
                        starts_at,ends_at,created_at,updated_at,version)
                    values(?,?,'ACTIVE','LEGACY-12M',?,'LEGACY-12M','Legacy Twelve Month Package',12,?,
                           999.90,20.00,'TRY',?,?,?,?,0)
                    """)) {
                insert.setObject(1, subscriptionId);
                insert.setObject(2, organizationId);
                insert.setObject(3, productId);
                insert.setObject(4, priceId);
                insert.setTimestamp(5, Timestamp.from(startsAt));
                insert.setTimestamp(6, Timestamp.from(endsAt));
                insert.setTimestamp(7, Timestamp.from(Instant.parse("2027-01-01T00:00:00Z")));
                insert.setTimestamp(8, Timestamp.from(Instant.parse("2027-01-02T00:00:00Z")));
                insert.executeUpdate();
            }
            connection.commit();
        }
    }

    private ProductFixture product(PlatformUser actor, String label, String name, int durationValue,
                                   SubscriptionDurationUnit unit, int sortOrder, boolean visible,
                                   PlatformProductStatus status, String netAmount) {
        PlatformProduct product = products.saveAndFlush(new PlatformProduct(unique(label), name, null, null,
                durationValue, unit, sortOrder, visible, actor.getId(), NOW));
        PlatformProductPrice price = null;
        if (netAmount != null) {
            price = prices.saveAndFlush(new PlatformProductPrice(product.getId(), new BigDecimal(netAmount),
                    new BigDecimal("20.00"), "TRY", TODAY, null, actor.getId(), NOW));
        }
        if (status == PlatformProductStatus.ACTIVE) {
            product.changeStatus(PlatformProductStatus.ACTIVE, actor.getId(), NOW);
        } else if (status == PlatformProductStatus.INACTIVE) {
            product.changeStatus(PlatformProductStatus.ACTIVE, actor.getId(), NOW);
            product.changeStatus(PlatformProductStatus.INACTIVE, actor.getId(), NOW);
        } else if (status == PlatformProductStatus.ARCHIVED) {
            product.changeStatus(PlatformProductStatus.ARCHIVED, actor.getId(), NOW);
        }
        if (status != PlatformProductStatus.DRAFT) products.saveAndFlush(product);
        return new ProductFixture(product, price);
    }

    private PlatformUser platformActor() {
        return platformUsers.saveAndFlush(new PlatformUser(unique("PHASE2-ADMIN"), null,
                "test-password-hash", "Phase", "Two"));
    }

    private Organization organization(String label) {
        return organizations.saveAndFlush(new Organization(label, unique(label)));
    }

    private PlatformProvisioningRequest provisioningRequest(UUID productId, Instant startsAt) {
        String suffix = UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
        return new PlatformProvisioningRequest("P2-" + suffix, "Phase 2 Organization " + suffix,
                "Phase 2 Company", null, null, null, null, null, "MAIN", "Main Branch", "Trabzon",
                null, null, null, "ADMIN-" + suffix, null, "StrongPass1", "Phase", "Admin",
                productId, startsAt);
    }

    private static void authenticatePlatform(PlatformUser actor) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                AuthenticatedUserPrincipal.platform(actor.getId(), actor.getUsername()), null,
                List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN"))));
    }

    private static void authenticateTenant(UUID organizationId, UserRole role) {
        var principal = new AuthenticatedUserPrincipal(UUID.randomUUID(), organizationId,
                "PHASE2-" + role, Set.of(role));
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                principal, null, List.of(new SimpleGrantedAuthority("ROLE_" + role.name()))));
    }

    private Flyway flyway(String schema, String target) {
        var configuration = Flyway.configure().dataSource(dataSource).schemas(schema).defaultSchema(schema);
        return (target == null ? configuration : configuration.target(target)).load();
    }

    private static String unique(String prefix) {
        return (prefix + "-" + UUID.randomUUID()).toUpperCase(Locale.ROOT);
    }

    private void dropDisposableSchema(String schema, String pattern) throws Exception {
        if (!schema.matches(pattern)) throw new IllegalStateException("Unsafe fixture schema: " + schema);
        try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            connection.setSchema("public");
            statement.execute("DROP SCHEMA IF EXISTS " + schema + " CASCADE");
        }
    }

    private record ProductFixture(PlatformProduct product, PlatformProductPrice price) {}

    @TestConfiguration(proxyBeanMethods = false)
    static class Phase2TestConfiguration {
        @Bean
        @Primary
        Clock phase2Clock() {
            return Clock.fixed(NOW, ZoneOffset.UTC);
        }
    }
}
