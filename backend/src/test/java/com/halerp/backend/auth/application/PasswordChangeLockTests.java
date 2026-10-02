package com.halerp.backend.auth.application;

import com.halerp.backend.auth.api.dto.ChangePasswordRequest;
import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.organization.persistence.*;
import com.halerp.backend.platform.persistence.PlatformUserRepository;
import com.halerp.backend.shared.security.*;
import com.halerp.backend.user.domain.*;
import com.halerp.backend.user.persistence.*;
import org.junit.jupiter.api.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class PasswordChangeLockTests {
    final OrganizationRepository organizations=mock(OrganizationRepository.class);
    final AppUserRepository users=mock(AppUserRepository.class);
    final PasswordEncoder passwords=mock(PasswordEncoder.class);
    final CurrentUser current=mock(CurrentUser.class);
    final UUID org=UUID.randomUUID(), id=UUID.randomUUID();
    final Organization organization=mock(Organization.class);
    AppUser user; AuthService service;
    @BeforeEach void setup(){
        when(organization.getId()).thenReturn(org);
        user=new AppUser(organization,"operator",null,"old-hash","Test","User",Set.of(UserRole.SALES));
        when(current.userId()).thenReturn(id);when(current.organizationId()).thenReturn(org);
        when(organizations.findByIdForUpdate(org)).thenReturn(Optional.of(organization));
        when(users.findByIdForUpdate(id)).thenReturn(Optional.of(user));
        when(passwords.matches("Previous-Password-1!","old-hash")).thenReturn(true);
        when(passwords.encode("New-Password-2!")).thenReturn("new-hash");
        service=new AuthService(organizations,mock(BranchRepository.class),users,mock(PlatformUserRepository.class),
                mock(UserBranchAccessRepository.class),passwords,mock(JwtTokenService.class),current,mock(AuditService.class));
    }
    @Test void normalPasswordChangeLocksBeforeReadingAndIncrementsOnce(){
        service.changePassword(new ChangePasswordRequest("Previous-Password-1!","New-Password-2!"));
        var order=inOrder(organizations,users);order.verify(organizations).findByIdForUpdate(org);order.verify(users).findByIdForUpdate(id);
        verify(users,never()).findById(any());assertThat(user.getPasswordHash()).isEqualTo("new-hash");assertThat(user.getSecurityVersion()).isEqualTo(1);
    }
    @Test void currentLockedSecurityStateIsPreserved(){
        user.setActive(false);user.replaceRoles(Set.of(UserRole.MANAGER));
        service.changePassword(new ChangePasswordRequest("Previous-Password-1!","New-Password-2!"));
        assertThat(user.isActive()).isFalse();assertThat(user.getRoles()).containsExactly(UserRole.MANAGER);assertThat(user.getSecurityVersion()).isEqualTo(3);
    }
    @Test void wrongCurrentPasswordDoesNotMutate(){
        assertThatThrownBy(()->service.changePassword(new ChangePasswordRequest("wrong","New-Password-2!"))).isInstanceOf(InvalidCredentialsException.class);
        assertThat(user.getSecurityVersion()).isZero();verify(users,never()).saveAndFlush(any());
    }
    @Test void existingPasswordPolicyStillRejectsWeakPassword(){
        assertThatThrownBy(()->service.changePassword(new ChangePasswordRequest("Previous-Password-1!","short"))).isInstanceOf(com.halerp.backend.user.application.InvalidPasswordException.class);
        assertThat(user.getPasswordHash()).isEqualTo("old-hash");verify(users,never()).saveAndFlush(any());
    }
    @Test void wrongOrganizationCannotMutate(){
        when(organization.getId()).thenReturn(UUID.randomUUID());
        assertThatThrownBy(()->service.changePassword(new ChangePasswordRequest("Previous-Password-1!","New-Password-2!"))).isInstanceOf(InvalidCredentialsException.class);
        verify(users,never()).saveAndFlush(any());
    }
}
