package com.halerp.backend.p5;

import com.halerp.backend.organization.persistence.OrganizationRepository;
import com.halerp.backend.platform.application.PlatformAdminInitializer;
import com.halerp.backend.platform.persistence.PlatformUserRepository;
import com.halerp.backend.user.application.BootstrapAdminInitializer;
import com.halerp.backend.user.persistence.AppUserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class P51BootstrapTests {
    @Test void tenantBootstrapIsAbsentByDefaultEvenWithStaleConfiguration() {
        new ApplicationContextRunner().withUserConfiguration(BootstrapAdminInitializer.class)
                .withPropertyValues("halerp.security.bootstrap.organization-code=MISSING", "halerp.security.bootstrap.admin-username=stale")
                .run(context -> assertThat(context).hasNotFailed().doesNotHaveBean(BootstrapAdminInitializer.class));
    }
    @Test void disabledTenantBootstrapNeverRequiresRepositoriesOrCredentials() {
        new ApplicationContextRunner().withUserConfiguration(BootstrapAdminInitializer.class)
                .withPropertyValues("halerp.security.bootstrap.enabled=false", "halerp.security.bootstrap.organization-code=MISSING")
                .run(context -> assertThat(context).hasNotFailed().doesNotHaveBean(BootstrapAdminInitializer.class));
    }
    @Test void platformBootstrapIsExplicitlyOptIn() {
        new ApplicationContextRunner().withUserConfiguration(PlatformAdminInitializer.class)
                .withPropertyValues("halerp.security.platform-admin.username=stale")
                .run(context -> assertThat(context).hasNotFailed().doesNotHaveBean(PlatformAdminInitializer.class));
    }
    @Test void existingPlatformAdministratorNoOpsWithoutRequiringOldCreationFields() {
        var users = mock(PlatformUserRepository.class); var encoder = mock(PasswordEncoder.class);
        when(users.existsByUsername("ADMIN")).thenReturn(true);
        new PlatformAdminInitializer("admin", "", "", "", "", users, encoder).run(null);
        verify(users, never()).saveAndFlush(any()); verifyNoInteractions(encoder);
    }
    @Test void enabledTenantBootstrapDoesNotSilentlyCreateMissingOrganization() {
        var organizations = mock(OrganizationRepository.class); var users = mock(AppUserRepository.class); var encoder = mock(PasswordEncoder.class);
        assertThatThrownBy(() -> new BootstrapAdminInitializer("MISSING", "admin", "StrongPassword1", organizations, users, encoder).run(null))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("not found");
        verify(organizations, never()).save(any()); verifyNoInteractions(users, encoder);
    }
    @Test void enabledPlatformBootstrapCannotCreateAnAdditionalAdministrator() {
        var users = mock(PlatformUserRepository.class); var encoder = mock(PasswordEncoder.class);
        when(users.count()).thenReturn(1L);
        assertThatThrownBy(() -> new PlatformAdminInitializer("another", "StrongPassword1", "First", "Last", "", users, encoder).run(null))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("already exists");
        verify(users, never()).saveAndFlush(any()); verifyNoInteractions(encoder);
    }
}
