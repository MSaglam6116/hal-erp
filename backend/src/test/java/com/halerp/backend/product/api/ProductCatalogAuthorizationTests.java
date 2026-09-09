package com.halerp.backend.product.api;

import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;

import java.lang.reflect.Method;
import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

class ProductCatalogAuthorizationTests {
    @Test
    void officialCatalogReadsKeepOperationalRolesAndConfigurationRequiresTenantAdministrators() {
        assertPolicy(OfficialCatalogController.class, "search", "SALES", "RECEIVING", "@accessControl.organization");
        assertPolicy(OfficialCatalogController.class, "configure", "ORG_ADMIN", "MANAGER", "@accessControl.organization");
        Method method=Arrays.stream(OfficialCatalogController.class.getDeclaredMethods())
                .filter(candidate -> candidate.getName().equals("configure")).findFirst().orElseThrow();
        assertThat(method.getAnnotation(PreAuthorize.class).value()).doesNotContain("SALES", "RECEIVING", "SUPER_ADMIN");
    }

    @Test
    void catalogReadsKeepOperationalRolesAndMutationsStayAdministrative() {
        assertPolicy(ProductController.class, "search", "SALES", "RECEIVING", "@accessControl.organization");
        assertPolicy(ProductCatalogController.class, "list", "SALES", "RECEIVING", "@accessControl.organization");
        assertPolicy(ProductCatalogController.class, "create", "ORG_ADMIN", "MANAGER", "@accessControl.organization");
        assertPolicy(ProductCatalogController.class, "active", "ORG_ADMIN", "MANAGER");
    }

    @Test
    void productMediaIsAlwaysProductScopedAndOnlyAdministratorsMayMutate() {
        assertPolicy(ProductMediaController.class, "get", "SALES", "RECEIVING", "@accessControl.product");
        assertPolicy(ProductMediaController.class, "replace", "ORG_ADMIN", "MANAGER", "@accessControl.product");
        assertPolicy(ProductMediaController.class, "remove", "ORG_ADMIN", "MANAGER", "@accessControl.product");
    }

    private static void assertPolicy(Class<?> controller, String methodName, String... fragments) {
        Method method = Arrays.stream(controller.getDeclaredMethods())
                .filter(candidate -> candidate.getName().equals(methodName))
                .findFirst()
                .orElseThrow();
        PreAuthorize annotation = method.getAnnotation(PreAuthorize.class);
        assertThat(annotation).isNotNull();
        assertThat(annotation.value()).contains(fragments);
    }
}
