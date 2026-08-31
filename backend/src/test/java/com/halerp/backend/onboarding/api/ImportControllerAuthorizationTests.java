package com.halerp.backend.onboarding.api;

import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;
import static org.assertj.core.api.Assertions.assertThat;

class ImportControllerAuthorizationTests {
    @Test void entireImportApiIsRestrictedToOrganizationAdministrators(){
        String policy=ImportController.class.getAnnotation(PreAuthorize.class).value();
        assertThat(policy).contains("ORG_ADMIN").doesNotContain("MANAGER","SALES","CASHIER","RECEIVING");
    }
}
