package com.halerp.backend.product.materialization;

import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.organization.persistence.OrganizationRepository;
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
import com.halerp.backend.product.application.OfficialCatalogMaterializationService;
import com.halerp.backend.product.application.ProductService;
import com.halerp.backend.product.domain.Product;
import com.halerp.backend.product.persistence.ProductRepository;
import com.halerp.backend.shared.domain.UnitOfMeasure;
import com.halerp.backend.shared.security.AuthenticatedUserPrincipal;
import com.halerp.backend.subscription.domain.SubscriptionDurationUnit;
import com.halerp.backend.user.domain.UserRole;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
class OfficialCatalogMaterializationPostgresTests {
    @Autowired OfficialCatalogMaterializationService materialization;
    @Autowired PlatformProvisioningService provisioning;
    @Autowired ProductService productService;
    @Autowired OrganizationRepository organizations;
    @Autowired ProductRepository products;
    @Autowired PlatformUserRepository platformUsers;
    @Autowired PlatformProductRepository platformProducts;
    @Autowired PlatformProductPriceRepository platformPrices;
    @Autowired JdbcTemplate jdbc;
    @Autowired EntityManager entityManager;

    @AfterEach
    void clearSecurity() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void existingOrganizationGets281LinksWhileInactiveIdentityCollisionAndActiveSelectorsArePreserved() {
        assertThat(activeVariantCount()).isEqualTo(281);
        Organization organization = organizations.saveAndFlush(new Organization("Existing materialization tenant", unique("MAT-EXIST")));
        List<Variant> variants = variants(2);
        Variant linkedVariant = variants.get(0);
        Variant collisionVariant = variants.get(1);
        UUID linkedProductId = UUID.randomUUID();
        jdbc.update("""
                insert into products(id,organization_id,code,name,default_unit,active,search_text,
                                     official_variant_id,created_at,updated_at)
                values(?,?,?,?,?,false,?,?,current_timestamp,current_timestamp)
                """, linkedProductId, organization.getId(), "KEEP-INACTIVE", "Tenant inactive product",
                unit(linkedVariant.notificationUnit()).name(), "KEEP INACTIVE", linkedVariant.id());
        String occupiedCode = baseCode(collisionVariant.sourceKey());
        Product custom = products.saveAndFlush(new Product(organization, occupiedCode, "Custom occupied code",
                null, UnitOfMeasure.BAG));

        assertThat(materialization.materialize(organization.getId())).isEqualTo(280);
        assertThat(materialization.materialize(organization.getId())).isZero();
        entityManager.flush();
        entityManager.clear();

        assertThat(products.findAllByOrganizationIdAndOfficialVariantIsNotNull(organization.getId())).hasSize(281);
        assertThat(jdbc.queryForObject("select count(*) from products where organization_id=?", Integer.class,
                organization.getId())).isEqualTo(282);
        Product linked = products.findById(linkedProductId).orElseThrow();
        assertThat(linked.getId()).isEqualTo(linkedProductId);
        assertThat(linked.getCode()).isEqualTo("KEEP-INACTIVE");
        assertThat(linked.getName()).isEqualTo("Tenant inactive product");
        assertThat(linked.getDefaultUnit()).isEqualTo(unit(linkedVariant.notificationUnit()));
        assertThat(linked.isActive()).isFalse();
        assertThat(linked.getOfficialVariant().getId()).isEqualTo(linkedVariant.id());
        Product generatedAfterCollision = products.findByOrganizationIdAndOfficialVariantId(
                organization.getId(), collisionVariant.id()).orElseThrow();
        assertThat(generatedAfterCollision.getId()).isNotEqualTo(custom.getId());
        assertThat(generatedAfterCollision.getCode()).isEqualTo(occupiedCode + "-1");
        assertThat(generatedAfterCollision.isActive()).isTrue();
        Product preservedCustom = products.findById(custom.getId()).orElseThrow();
        assertThat(preservedCustom.getCode()).isEqualTo(occupiedCode);
        assertThat(preservedCustom.getOfficialVariant()).isNull();

        authenticateTenant(organization.getId());
        var activeSelector = productService.search(organization.getId(), "", null, null, null, true, 0, 50);
        var inactiveSelector = productService.search(organization.getId(), "", null, null, null, false, 0, 50);
        assertThat(activeSelector.totalElements()).isEqualTo(281);
        assertThat(activeSelector.content()).allMatch(row -> row.active() && row.organizationId().equals(organization.getId()));
        assertThat(activeSelector.content()).extracting(row -> row.id()).doesNotContain(linkedProductId);
        assertThat(inactiveSelector.totalElements()).isEqualTo(1);
        assertThat(inactiveSelector.content()).extracting(row -> row.id()).containsExactly(linkedProductId);
    }

    @Test
    void provisioningMaterializesEveryOfficialVariantForEachNewTenantWithoutCrossTenantProductIdentity() {
        PlatformUser actor = platformUsers.saveAndFlush(new PlatformUser(unique("MAT-PLATFORM"), null,
                "test-password-hash", "Materialization", "Admin"));
        Instant now = Instant.now();
        PlatformProduct subscriptionProduct = platformProducts.saveAndFlush(new PlatformProduct(
                unique("MAT-PACKAGE"), "Materialization package", null, null, 1,
                SubscriptionDurationUnit.MONTHS, 1, true, actor.getId(), now));
        platformPrices.saveAndFlush(new PlatformProductPrice(subscriptionProduct.getId(), new BigDecimal("100.00"),
                new BigDecimal("20.00"), "TRY", LocalDate.now(PlatformCatalogService.BUSINESS_ZONE), null,
                actor.getId(), now));
        subscriptionProduct.changeStatus(PlatformProductStatus.ACTIVE, actor.getId(), now);
        platformProducts.saveAndFlush(subscriptionProduct);
        authenticatePlatform(actor);

        var first = provisioning.provision(request("MAT-A", subscriptionProduct.getId(), now.minusSeconds(60)));
        var second = provisioning.provision(request("MAT-B", subscriptionProduct.getId(), now.minusSeconds(60)));

        List<Product> firstProducts = products.findAllByOrganizationIdAndOfficialVariantIsNotNull(first.organizationId());
        List<Product> secondProducts = products.findAllByOrganizationIdAndOfficialVariantIsNotNull(second.organizationId());
        assertThat(firstProducts).hasSize(281).allMatch(Product::isActive);
        assertThat(secondProducts).hasSize(281).allMatch(Product::isActive);
        assertThat(firstProducts).extracting(product -> product.getOfficialVariant().getId())
                .containsExactlyInAnyOrderElementsOf(secondProducts.stream()
                        .map(product -> product.getOfficialVariant().getId()).toList());
        Set<UUID> firstIds = new HashSet<>(firstProducts.stream().map(Product::getId).toList());
        assertThat(secondProducts).extracting(Product::getId).doesNotContainAnyElementsOf(firstIds);
        assertThat(firstProducts).allMatch(product -> product.getOrganization().getId().equals(first.organizationId()));
        assertThat(secondProducts).allMatch(product -> product.getOrganization().getId().equals(second.organizationId()));
    }

    private int activeVariantCount() {
        return jdbc.queryForObject("""
                select count(*) from official_product_variants v
                join official_products p on p.id=v.product_id
                where p.active=true and v.active=true
                """, Integer.class);
    }

    private List<Variant> variants(int limit) {
        return jdbc.query("""
                select id,source_key,notification_unit
                from official_product_variants order by source_key limit ?
                """, (row, index) -> new Variant(row.getObject("id", UUID.class), row.getString("source_key"),
                row.getString("notification_unit")), limit);
    }

    private static PlatformProvisioningRequest request(String prefix, UUID productId, Instant startsAt) {
        String suffix = UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
        return new PlatformProvisioningRequest(prefix + "-" + suffix, prefix + " Organization", prefix + " Company",
                null, null, null, null, null, "MAIN", "Main Branch", "Trabzon", null, null, null,
                "ADMIN-" + suffix, null, "StrongPass1", "Materialization", "Admin", productId, startsAt);
    }

    private static void authenticateTenant(UUID organizationId) {
        var principal = new AuthenticatedUserPrincipal(UUID.randomUUID(), organizationId, "materialization-admin",
                Set.of(UserRole.ORG_ADMIN));
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                principal, null, List.of(new SimpleGrantedAuthority("ROLE_ORG_ADMIN"))));
    }

    private static void authenticatePlatform(PlatformUser actor) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                AuthenticatedUserPrincipal.platform(actor.getId(), actor.getUsername()), null,
                List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN"))));
    }

    private static String baseCode(String sourceKey) {
        return sourceKey.replace("HKS_TEBLIG:", "TBL-").replace(':', '-');
    }

    private static UnitOfMeasure unit(String notificationUnit) {
        return switch (notificationUnit) {
            case "Kg" -> UnitOfMeasure.KG;
            case "Adet" -> UnitOfMeasure.PIECE;
            case "Bağ" -> UnitOfMeasure.BUNCH;
            default -> throw new IllegalArgumentException(notificationUnit);
        };
    }

    private static String unique(String prefix) {
        return (prefix + "-" + UUID.randomUUID()).toUpperCase(Locale.ROOT);
    }

    private record Variant(UUID id, String sourceKey, String notificationUnit) {}
}
