package com.halerp.backend.organization.api;

import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;

import static org.assertj.core.api.Assertions.assertThat;

class OrganizationStructureControllerAuthorizationTests {
    @Test void companyAndBranchControllersRemainOrgAdminOnly(){assertThat(CompanyController.class.getAnnotation(PreAuthorize.class).value()).contains("ORG_ADMIN");assertThat(BranchController.class.getAnnotation(PreAuthorize.class).value()).contains("ORG_ADMIN");}
}
