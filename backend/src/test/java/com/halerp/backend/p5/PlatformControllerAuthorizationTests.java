package com.halerp.backend.p5;

import com.halerp.backend.platform.api.PlatformAuditController;
import com.halerp.backend.platform.api.PlatformOrganizationController;
import com.halerp.backend.platform.api.PlatformSubscriptionController;
import com.halerp.backend.user.api.UserController;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;

import static org.assertj.core.api.Assertions.assertThat;

class PlatformControllerAuthorizationTests {
    @Test
    void everyPlatformAdministrationControllerRequiresOnlySuperAdmin() {
        assertSuperAdminOnly(PlatformAuditController.class);
        assertSuperAdminOnly(PlatformOrganizationController.class);
        assertSuperAdminOnly(PlatformSubscriptionController.class);
        assertSuperAdminOnly(com.halerp.backend.platform.api.PlatformProductController.class);
        assertSuperAdminOnly(com.halerp.backend.platform.api.PlatformDashboardController.class);
    }

    @Test
    void tenantUserControllerExcludesSuperAdminAndManager() {
        PreAuthorize policy = UserController.class.getAnnotation(PreAuthorize.class);

        assertThat(policy).isNotNull();
        assertThat(policy.value())
                .isEqualTo("hasRole('ORG_ADMIN')")
                .doesNotContain("SUPER_ADMIN", "MANAGER");
    }

    private static void assertSuperAdminOnly(Class<?> controller) {
        PreAuthorize policy = controller.getAnnotation(PreAuthorize.class);
        assertThat(policy).as("%s authorization", controller.getSimpleName()).isNotNull();
        assertThat(policy.value()).isEqualTo("hasRole('SUPER_ADMIN')");
    }
}
