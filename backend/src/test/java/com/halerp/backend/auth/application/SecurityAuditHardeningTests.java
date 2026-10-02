package com.halerp.backend.auth.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.AuditAction;
import com.halerp.backend.audit.domain.AuditEvent;
import com.halerp.backend.audit.domain.AuditEntityType;
import com.halerp.backend.auth.api.dto.ChangePasswordRequest;
import com.halerp.backend.organization.application.OrganizationService;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.organization.persistence.BranchRepository;
import com.halerp.backend.organization.persistence.OrganizationRepository;
import com.halerp.backend.platform.domain.PlatformUser;
import com.halerp.backend.platform.persistence.PlatformUserRepository;
import com.halerp.backend.shared.security.CurrentUser;
import com.halerp.backend.shared.security.JwtTokenService;
import com.halerp.backend.user.persistence.AppUserRepository;
import com.halerp.backend.user.persistence.UserBranchAccessRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class SecurityAuditHardeningTests {
    @Test void platformUserAuditSupportsAPlatformActorWithoutTenantScope(){PlatformUser actor=new PlatformUser("PLATFORM_ADMIN",null,"hash","Platform","Admin");UUID id=UUID.randomUUID();ReflectionTestUtils.setField(actor,"id",id);AuditEvent event=new AuditEvent(null,null,actor,AuditEntityType.PLATFORM_USER,id,AuditAction.PASSWORD_CHANGE,Instant.parse("2026-01-01T00:00:00Z"),Map.of("username","PLATFORM_ADMIN"));assertThat(event.getOrganization()).isNull();assertThat(event.getActorPlatformUser()).isSameAs(actor);assertThat(event.getEntityType()).isEqualTo(AuditEntityType.PLATFORM_USER);}
    @Test void organizationActivationAndDeactivationAuditTheAuthoritativeTransition() {
        OrganizationRepository repository=mock(OrganizationRepository.class);AuditService audit=mock(AuditService.class);Organization organization=new Organization("Tenant","TENANT");UUID id=UUID.randomUUID();ReflectionTestUtils.setField(organization,"id",id);when(repository.findById(id)).thenReturn(Optional.of(organization));when(repository.saveAndFlush(organization)).thenReturn(organization);OrganizationService service=new OrganizationService(repository,audit);
        service.updateActive(id,false);service.updateActive(id,true);
        verify(audit).recordPlatform(eq(id),eq(AuditEntityType.ORGANIZATION),eq(id),eq(AuditAction.DEACTIVATE),argThat(metadata->Boolean.TRUE.equals(metadata.get("fromActive"))&&Boolean.FALSE.equals(metadata.get("toActive"))));
        verify(audit).recordPlatform(eq(id),eq(AuditEntityType.ORGANIZATION),eq(id),eq(AuditAction.ACTIVATE),argThat(metadata->Boolean.FALSE.equals(metadata.get("fromActive"))&&Boolean.TRUE.equals(metadata.get("toActive"))));
    }

    @Test void organizationAuditFailureIsNotSwallowed() {
        OrganizationRepository repository=mock(OrganizationRepository.class);AuditService audit=mock(AuditService.class);Organization organization=new Organization("Tenant","TENANT");UUID id=UUID.randomUUID();ReflectionTestUtils.setField(organization,"id",id);when(repository.findById(id)).thenReturn(Optional.of(organization));when(repository.saveAndFlush(organization)).thenReturn(organization);doThrow(new IllegalStateException("audit failed")).when(audit).recordPlatform(any(),any(),any(),any(),anyMap());
        assertThatThrownBy(()->new OrganizationService(repository,audit).updateActive(id,false)).isInstanceOf(IllegalStateException.class).hasMessage("audit failed");
    }

    @Test void platformPasswordChangeAuditsWithoutCredentialMaterial() {
        OrganizationRepository organizations=mock(OrganizationRepository.class);BranchRepository branches=mock(BranchRepository.class);AppUserRepository users=mock(AppUserRepository.class);PlatformUserRepository platformUsers=mock(PlatformUserRepository.class);UserBranchAccessRepository assignments=mock(UserBranchAccessRepository.class);PasswordEncoder passwords=mock(PasswordEncoder.class);JwtTokenService tokens=mock(JwtTokenService.class);CurrentUser current=mock(CurrentUser.class);AuditService audit=mock(AuditService.class);UUID id=UUID.randomUUID();PlatformUser user=new PlatformUser("PLATFORM_ADMIN",null,"old-hash","Platform","Admin");ReflectionTestUtils.setField(user,"id",id);when(passwords.encode(anyString())).thenReturn("new-hash");when(passwords.matches("CurrentPass1!","old-hash")).thenReturn(true);when(current.isPlatformAdmin()).thenReturn(true);when(current.userId()).thenReturn(id);when(platformUsers.findByIdForUpdate(id)).thenReturn(Optional.of(user));when(platformUsers.saveAndFlush(user)).thenReturn(user);
        AuthService service=new AuthService(organizations,branches,users,platformUsers,assignments,passwords,tokens,current,audit,new LoginAttemptLimiter(java.time.Clock.systemUTC()));service.changePassword(new ChangePasswordRequest("CurrentPass1!","Kirmizi-Elma-57!"));
        verify(audit).recordPlatform(isNull(),eq(AuditEntityType.PLATFORM_USER),eq(id),eq(AuditAction.PASSWORD_CHANGE),argThat(metadata->metadata.equals(Map.of("username","PLATFORM_ADMIN"))&&!metadata.toString().contains("hash")&&!metadata.toString().contains("Kirmizi")));
        assertThat(user.getSecurityVersion()).isEqualTo(1);
    }
}
