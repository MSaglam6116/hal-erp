package com.halerp.backend.p5;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.auth.api.dto.LoginRequest;
import com.halerp.backend.auth.application.*;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.organization.persistence.*;
import com.halerp.backend.platform.domain.PlatformUser;
import com.halerp.backend.platform.persistence.PlatformUserRepository;
import com.halerp.backend.shared.security.*;
import com.halerp.backend.user.domain.*;
import com.halerp.backend.user.persistence.*;
import org.junit.jupiter.api.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import java.time.Instant;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class P51UnifiedLoginTests {
    private final OrganizationRepository organizations = mock(OrganizationRepository.class);
    private final AppUserRepository tenants = mock(AppUserRepository.class);
    private final PlatformUserRepository platforms = mock(PlatformUserRepository.class);
    private final PasswordEncoder passwords = mock(PasswordEncoder.class);
    private final JwtTokenService tokens = mock(JwtTokenService.class);
    private AuthService auth;
    @BeforeEach void setup() {
        when(passwords.encode(anyString())).thenReturn("dummy-hash");
        auth = new AuthService(organizations, mock(BranchRepository.class), tenants, platforms,
                mock(UserBranchAccessRepository.class), passwords, tokens, mock(CurrentUser.class), mock(AuditService.class));
    }
    @Test void organizationCodeSelectsOnlyTenantRealm() {
        var organization = mock(Organization.class); var user = mock(AppUser.class); UUID id = UUID.randomUUID();
        when(organization.getId()).thenReturn(id); when(organization.isActive()).thenReturn(true);
        when(organizations.findByCode("TENANT")).thenReturn(Optional.of(organization));
        when(tenants.findByOrganizationIdAndUsername(id, "ADMIN")).thenReturn(Optional.of(user));
        when(user.getPasswordHash()).thenReturn("tenant-hash"); when(user.isActive()).thenReturn(true);
        when(passwords.matches("password", "tenant-hash")).thenReturn(true);
        when(tokens.issue(user)).thenReturn(new JwtTokenService.IssuedToken("tenant-token", Instant.now()));
        assertThat(auth.login(new LoginRequest(" tenant ", "admin", "password")).accountType()).isEqualTo(AccountType.ORGANIZATION);
        verifyNoInteractions(platforms);
    }
    @Test void blankOrganizationCodeSelectsOnlyPlatformRealm() {
        var user = mock(PlatformUser.class);
        when(platforms.findByUsername("ADMIN")).thenReturn(Optional.of(user)); when(user.getRole()).thenReturn(UserRole.SUPER_ADMIN);
        when(user.getPasswordHash()).thenReturn("platform-hash"); when(user.isActive()).thenReturn(true);
        when(passwords.matches("password", "platform-hash")).thenReturn(true);
        when(tokens.issue(user)).thenReturn(new JwtTokenService.IssuedToken("platform-token", Instant.now()));
        assertThat(auth.login(new LoginRequest("  ", "admin", "password")).accountType()).isEqualTo(AccountType.PLATFORM);
        verifyNoInteractions(organizations, tenants);
    }
    @Test void missingTenantNeverFallsBackToMatchingPlatformUsername() {
        assertThatThrownBy(() -> auth.login(new LoginRequest("MISSING", "admin", "password"))).isInstanceOf(InvalidCredentialsException.class);
        verify(passwords).matches("password", "dummy-hash"); verifyNoInteractions(platforms, tenants, tokens);
    }
    @Test void wrongTenantPasswordNeverFallsBackToPlatform() {
        var organization = mock(Organization.class); var user = mock(AppUser.class); UUID id = UUID.randomUUID();
        when(organization.getId()).thenReturn(id); when(organization.isActive()).thenReturn(true);
        when(organizations.findByCode("TENANT")).thenReturn(Optional.of(organization));
        when(tenants.findByOrganizationIdAndUsername(id, "ADMIN")).thenReturn(Optional.of(user));
        when(user.getPasswordHash()).thenReturn("tenant-hash"); when(user.isActive()).thenReturn(true);
        assertThatThrownBy(() -> auth.login(new LoginRequest("TENANT", "admin", "wrong"))).isInstanceOf(InvalidCredentialsException.class);
        verifyNoInteractions(platforms, tokens);
    }
    @Test void failedPlatformAuthenticationNeverSearchesTenantAccounts() {
        assertThatThrownBy(() -> auth.login(new LoginRequest(null, "admin", "password"))).isInstanceOf(InvalidCredentialsException.class);
        verifyNoInteractions(organizations, tenants, tokens);
    }
}
