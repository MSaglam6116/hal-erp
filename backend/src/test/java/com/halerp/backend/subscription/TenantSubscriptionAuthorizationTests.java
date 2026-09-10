package com.halerp.backend.subscription;

import com.halerp.backend.subscription.api.OrganizationSubscriptionController;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;

import static org.assertj.core.api.Assertions.assertThat;

class TenantSubscriptionAuthorizationTests {
    @Test
    void statusRemainsARecoveryPathWhileCommercialOverviewIsAdminManagerOnly() throws Exception {
        String statusPolicy = OrganizationSubscriptionController.class.getAnnotation(PreAuthorize.class).value();
        String overviewPolicy = OrganizationSubscriptionController.class.getMethod("overview")
                .getAnnotation(PreAuthorize.class).value();

        assertThat(statusPolicy).contains("ORG_ADMIN", "MANAGER", "SALES", "RECEIVING", "CASHIER")
                .doesNotContain("SUPER_ADMIN");
        assertThat(overviewPolicy).contains("ORG_ADMIN", "MANAGER")
                .doesNotContain("SUPER_ADMIN", "SALES", "RECEIVING", "CASHIER");
    }
}
