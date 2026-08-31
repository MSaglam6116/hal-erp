package com.halerp.backend.onboarding.application;

import com.halerp.backend.BackendApplication;
import com.halerp.backend.onboarding.domain.ImportBatch;
import com.halerp.backend.onboarding.domain.ImportBatchStatus;
import com.halerp.backend.onboarding.domain.ImportType;
import com.halerp.backend.onboarding.persistence.ImportBatchRepository;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.organization.persistence.OrganizationRepository;
import com.halerp.backend.shared.security.AuthenticatedUserPrincipal;
import com.halerp.backend.user.domain.AppUser;
import com.halerp.backend.user.domain.UserRole;
import com.halerp.backend.user.persistence.AppUserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(classes = BackendApplication.class)
@Transactional
class ImportLifecyclePostgresTests {
    @Autowired OrganizationRepository organizations;
    @Autowired AppUserRepository users;
    @Autowired ImportBatchRepository batches;
    @Autowired ImportLifecycleService lifecycle;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void completedResponseMaterializesInsideTransactionAndRetryIsRejectedAsImportError() {
        Organization organization = organizations.save(
                new Organization("Import lifecycle test", "IMPLIFE-" + UUID.randomUUID()));
        AppUser actor = users.save(new AppUser(organization, "admin-" + UUID.randomUUID(), null,
                "not-a-runtime-credential", "Import", "Tester", Set.of(UserRole.ORG_ADMIN)));
        ImportBatch batch = new ImportBatch(organization, ImportType.PRODUCT, "products.csv", null, actor);
        batch.validated(0, 0, 0);
        batch.beginImport();
        batches.saveAndFlush(batch);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                new AuthenticatedUserPrincipal(actor.getId(), organization.getId(), actor.getUsername(), actor.getRoles()),
                null, Set.of()));

        var response = lifecycle.complete(batch.getId());

        assertThat(response.status()).isEqualTo(ImportBatchStatus.COMPLETED);
        assertThat(response.createdByUsername()).isEqualTo(actor.getUsername());
        assertThatThrownBy(() -> lifecycle.begin(batch.getId()))
                .isInstanceOf(OnboardingImportException.class)
                .hasMessage("Paket içe aktarma için hazır değil.");
    }
}
