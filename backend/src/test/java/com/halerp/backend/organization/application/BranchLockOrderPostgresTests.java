package com.halerp.backend.organization.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.organization.api.dto.UpdateOperatingModeRequest;
import com.halerp.backend.organization.domain.Branch;
import com.halerp.backend.organization.domain.BusinessMode;
import com.halerp.backend.organization.domain.Company;
import com.halerp.backend.organization.domain.OperatingModePolicy;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.organization.persistence.BranchRepository;
import com.halerp.backend.organization.persistence.CompanyRepository;
import com.halerp.backend.organization.persistence.OrganizationRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class BranchLockOrderPostgresTests {
    @Autowired OrganizationRepository organizations;
    @Autowired CompanyRepository companies;
    @Autowired BranchRepository branches;
    @Autowired BranchService branchService;
    @MockitoBean AuditService auditService;

    @Test
    void concurrentActiveAndOperatingModeMutationsCompleteForTheSameBranch() throws Exception {
        String suffix = UUID.randomUUID().toString();
        Organization organization = organizations.saveAndFlush(
                new Organization("Lock order organization", "LOCK-" + suffix));
        Company company = companies.saveAndFlush(
                new Company(organization, "Lock order company", null, null, null, null, null));
        Branch branch = branches.saveAndFlush(
                new Branch(company, "Lock order branch", "LOCK-" + suffix, "Test city", null, null, null));

        CyclicBarrier start = new CyclicBarrier(2);
        try (var workers = Executors.newFixedThreadPool(2)) {
            var activeMutation = workers.submit(() -> {
                start.await(10, TimeUnit.SECONDS);
                return branchService.updateActive(branch.getId(), false);
            });
            var modeMutation = workers.submit(() -> {
                start.await(10, TimeUnit.SECONDS);
                return branchService.updateOperatingMode(branch.getId(),
                        new UpdateOperatingModeRequest(
                                OperatingModePolicy.MIXED, BusinessMode.COMMISSION_AGENT));
            });

            assertThat(activeMutation.get(20, TimeUnit.SECONDS).active()).isFalse();
            assertThat(modeMutation.get(20, TimeUnit.SECONDS).operatingModePolicy())
                    .isEqualTo(OperatingModePolicy.MIXED);
        }

        Branch updated = branches.findById(branch.getId()).orElseThrow();
        assertThat(updated.isActive()).isFalse();
        assertThat(updated.getOperatingModePolicy()).isEqualTo(OperatingModePolicy.MIXED);
        assertThat(updated.getDefaultBusinessMode()).isEqualTo(BusinessMode.COMMISSION_AGENT);
        assertThat(updated.getCompany().getId()).isEqualTo(company.getId());
        assertThat(companies.findById(company.getId())).get()
                .extracting(savedCompany -> savedCompany.getOrganization().getId())
                .isEqualTo(organization.getId());
    }
}
