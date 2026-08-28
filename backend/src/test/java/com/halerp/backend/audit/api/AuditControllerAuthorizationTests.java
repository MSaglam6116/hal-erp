package com.halerp.backend.audit.api;

import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;

import static org.assertj.core.api.Assertions.assertThat;

class AuditControllerAuthorizationTests {
    @Test
    void auditReadsAreLimitedToOrganizationAdministratorAndManager() {
        String policy = AuditController.class.getAnnotation(PreAuthorize.class).value();
        assertThat(policy).contains("ORG_ADMIN", "MANAGER")
                .doesNotContain("SALES", "RECEIVING", "CASHIER");
    }
}
