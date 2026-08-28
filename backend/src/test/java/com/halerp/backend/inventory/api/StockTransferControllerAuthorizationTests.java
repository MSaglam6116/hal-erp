package com.halerp.backend.inventory.api;

import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

class StockTransferControllerAuthorizationTests {
    @Test void mutationsAreRestrictedToAdministrators() {
        for (String name : new String[]{"create", "update", "cancel", "complete", "reverse"}) {
            var method = Arrays.stream(StockTransferController.class.getDeclaredMethods())
                    .filter(candidate -> candidate.getName().equals(name)).findFirst().orElseThrow();
            assertThat(method.getAnnotation(PreAuthorize.class).value())
                    .contains("ORG_ADMIN", "MANAGER").doesNotContain("SALES", "RECEIVING", "CASHIER");
        }
    }

    @Test void readsAllowInventoryRolesButNotCashier() {
        for (String name : new String[]{"detail", "list"}) {
            var method = Arrays.stream(StockTransferController.class.getDeclaredMethods())
                    .filter(candidate -> candidate.getName().equals(name)).findFirst().orElseThrow();
            assertThat(method.getAnnotation(PreAuthorize.class).value())
                    .contains("ORG_ADMIN", "MANAGER", "SALES", "RECEIVING").doesNotContain("CASHIER");
        }
    }
}
