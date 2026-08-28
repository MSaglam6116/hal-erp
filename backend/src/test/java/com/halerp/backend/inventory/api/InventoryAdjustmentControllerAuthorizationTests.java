package com.halerp.backend.inventory.api;

import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

class InventoryAdjustmentControllerAuthorizationTests {
    @Test
    void createIsRestrictedToStockAdministratorsAndBranchAccess() {
        var method = Arrays.stream(InventoryAdjustmentController.class.getDeclaredMethods())
                .filter(candidate -> candidate.getName().equals("create")).findFirst().orElseThrow();
        String policy = method.getAnnotation(PreAuthorize.class).value();
        assertThat(policy).contains("ORG_ADMIN", "MANAGER", "@accessControl.branch")
                .doesNotContain("SALES", "RECEIVING", "CASHIER");
    }

    @Test
    void detailKeepsExistingInventoryReadRolesAndExcludesCashier() {
        var method = Arrays.stream(InventoryAdjustmentController.class.getDeclaredMethods())
                .filter(candidate -> candidate.getName().equals("detail")).findFirst().orElseThrow();
        String policy = method.getAnnotation(PreAuthorize.class).value();
        assertThat(policy).contains("ORG_ADMIN", "MANAGER", "SALES", "RECEIVING")
                .doesNotContain("CASHIER");
    }

    @Test
    void reverseIsRestrictedToStockAdministrators() {
        var method = Arrays.stream(InventoryAdjustmentController.class.getDeclaredMethods())
                .filter(candidate -> candidate.getName().equals("reverse")).findFirst().orElseThrow();
        String policy = method.getAnnotation(PreAuthorize.class).value();
        assertThat(policy).contains("ORG_ADMIN", "MANAGER")
                .doesNotContain("SALES", "RECEIVING", "CASHIER");
    }
}
