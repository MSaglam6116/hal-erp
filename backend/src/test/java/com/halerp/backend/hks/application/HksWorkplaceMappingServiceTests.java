package com.halerp.backend.hks.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.hks.api.dto.CreateHksWorkplaceMappingRequest;
import com.halerp.backend.hks.domain.*;
import com.halerp.backend.hks.persistence.*;
import com.halerp.backend.organization.domain.*;
import com.halerp.backend.organization.persistence.BranchRepository;
import com.halerp.backend.shared.security.CurrentUser;
import com.halerp.backend.user.domain.AppUser;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class HksWorkplaceMappingServiceTests {
    @Test void mappingStartsInactiveAndRequiresExplicitAdministratorActivation() {
        Fixture f = fixture();
        when(f.repository.saveAndFlush(any())).thenAnswer(invocation -> {
            HksWorkplaceMapping mapping = invocation.getArgument(0);
            ReflectionTestUtils.setField(mapping, "id", f.mappingId); return mapping;
        });
        var response = f.service.create(new CreateHksWorkplaceMappingRequest(
                f.accountId, f.branchId, "DEPO", "external-42", "Safe snapshot"));
        assertThat(response.active()).isFalse();
        assertThat(response.verificationStatus()).isEqualTo(HksWorkplaceVerificationStatus.UNVERIFIED);

        HksWorkplaceMapping saved = f.captureSaved();
        when(f.repository.findByIdForUpdate(f.mappingId, f.organizationId)).thenReturn(Optional.of(saved));
        var activated = f.service.activate(f.mappingId);
        assertThat(activated.active()).isTrue();
        assertThat(activated.verificationStatus()).isEqualTo(HksWorkplaceVerificationStatus.APPROVED);
        assertThat(activated.verifiedByUserId()).isEqualTo(f.actorId);
    }

    @Test void crossOrganizationBranchOrAccountIsIndistinguishableFromMissingResource() {
        Fixture f = fixture();
        when(f.accounts.findByIdAndOrganizationId(f.accountId, f.organizationId)).thenReturn(Optional.empty());
        var request = new CreateHksWorkplaceMappingRequest(f.accountId, f.branchId, "SUBE", "1", null);
        assertThatThrownBy(() -> f.service.create(request)).isInstanceOf(HksResourceNotFoundException.class)
                .hasMessage("HKS resource not found");
        verify(f.branches, never()).findById(any());

        when(f.accounts.findByIdAndOrganizationId(f.accountId, f.organizationId)).thenReturn(Optional.of(f.account));
        when(f.branches.findById(f.branchId)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> f.service.create(request)).isInstanceOf(HksResourceNotFoundException.class)
                .hasMessage("HKS resource not found");
    }

    private static Fixture fixture() {
        HksWorkplaceMappingRepository repository = mock(HksWorkplaceMappingRepository.class);
        HksAccountRepository accounts = mock(HksAccountRepository.class); BranchRepository branches = mock(BranchRepository.class);
        CurrentUser current = mock(CurrentUser.class); AuditService audit = mock(AuditService.class);
        EntityManager entityManager = mock(EntityManager.class);
        UUID organizationId = UUID.randomUUID(), accountId = UUID.randomUUID(), branchId = UUID.randomUUID();
        UUID actorId = UUID.randomUUID(), mappingId = UUID.randomUUID();
        Organization organization = mock(Organization.class); HksAccount account = mock(HksAccount.class);
        Company company = mock(Company.class); Branch branch = mock(Branch.class); AppUser actor = mock(AppUser.class);
        when(organization.getId()).thenReturn(organizationId); when(account.getId()).thenReturn(accountId);
        when(account.getOrganization()).thenReturn(organization); when(company.getOrganization()).thenReturn(organization);
        when(branch.getId()).thenReturn(branchId); when(branch.getCompany()).thenReturn(company); when(actor.getId()).thenReturn(actorId);
        when(current.organizationId()).thenReturn(organizationId); when(current.userId()).thenReturn(actorId);
        when(accounts.findByIdAndOrganizationId(accountId, organizationId)).thenReturn(Optional.of(account));
        when(branches.findById(branchId)).thenReturn(Optional.of(branch));
        when(entityManager.getReference(AppUser.class, actorId)).thenReturn(actor);
        return new Fixture(repository, accounts, branches, current, audit, entityManager, organizationId,
                accountId, branchId, actorId, mappingId, organization, account, branch, actor,
                new HksWorkplaceMappingService(repository, accounts, branches, current, audit, entityManager));
    }

    private record Fixture(HksWorkplaceMappingRepository repository, HksAccountRepository accounts,
            BranchRepository branches, CurrentUser current, AuditService audit, EntityManager entityManager,
            UUID organizationId, UUID accountId, UUID branchId, UUID actorId, UUID mappingId,
            Organization organization, HksAccount account, Branch branch, AppUser actor,
            HksWorkplaceMappingService service) {
        HksWorkplaceMapping captureSaved() {
            var captor = org.mockito.ArgumentCaptor.forClass(HksWorkplaceMapping.class);
            verify(repository, atLeastOnce()).saveAndFlush(captor.capture());
            return captor.getAllValues().getFirst();
        }
    }
}
