package com.halerp.backend.inventory.api;

import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

class InventoryMovementControllerAuthorizationTests {
    @Test
    void historyEndpointsUseInventoryReadRolesAndBranchOrLotAccess() {
        var methods = Arrays.stream(InventoryController.class.getDeclaredMethods())
                .filter(method -> method.getName().endsWith("Movements")).toList();
        assertThat(methods).hasSize(3).allSatisfy(method -> {
            String policy = method.getAnnotation(PreAuthorize.class).value();
            assertThat(policy).contains("ORG_ADMIN", "MANAGER", "SALES", "RECEIVING")
                    .doesNotContain("CASHIER");
            assertThat(policy).containsAnyOf("@accessControl.branch", "@accessControl.lot");
        });
    }

    @Test
    void operationSummaryUsesInventoryReadRolesAndBranchAccess() throws NoSuchMethodException {
        var method = Arrays.stream(InventoryController.class.getDeclaredMethods())
                .filter(candidate -> candidate.getName().equals("getOperationSummary")).findFirst().orElseThrow();
        String policy = method.getAnnotation(PreAuthorize.class).value();
        assertThat(policy).contains("ORG_ADMIN", "MANAGER", "SALES", "RECEIVING", "@accessControl.branch")
                .doesNotContain("CASHIER");
    }
}
