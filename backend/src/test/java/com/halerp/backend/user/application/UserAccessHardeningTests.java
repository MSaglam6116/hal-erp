package com.halerp.backend.user.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.*;
import com.halerp.backend.organization.domain.*;
import com.halerp.backend.organization.persistence.*;
import com.halerp.backend.shared.security.CurrentUser;
import com.halerp.backend.user.api.dto.UpdateUserAccessRequest;
import com.halerp.backend.user.domain.*;
import com.halerp.backend.user.persistence.*;
import org.junit.jupiter.api.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class UserAccessHardeningTests {
    private final AppUserRepository users=mock(AppUserRepository.class); private final UserBranchAccessRepository assignments=mock(UserBranchAccessRepository.class); private final BranchRepository branches=mock(BranchRepository.class); private final OrganizationRepository organizations=mock(OrganizationRepository.class); private final PasswordEncoder passwords=mock(PasswordEncoder.class); private final CurrentUser current=mock(CurrentUser.class); private final AuditService audit=mock(AuditService.class);
    private final UserService service=new UserService(users,assignments,branches,organizations,passwords,current,audit);
    private Organization organization; private AppUser actor,target; private UUID organizationId,actorId,targetId; private Branch trb,rze;
    @BeforeEach void setup(){organization=mock(Organization.class);organizationId=UUID.randomUUID();actorId=UUID.randomUUID();targetId=UUID.randomUUID();when(organization.getId()).thenReturn(organizationId);actor=user(actorId,Set.of(UserRole.ORG_ADMIN));target=user(targetId,Set.of(UserRole.SALES));when(current.organizationId()).thenReturn(organizationId);when(current.userId()).thenReturn(actorId);when(organizations.findByIdForUpdate(organizationId)).thenReturn(Optional.of(organization));when(users.findByIdForUpdate(targetId)).thenReturn(Optional.of(target));when(users.saveAndFlush(any())).thenAnswer(i->i.getArgument(0));trb=branch(true,"TRB");rze=branch(true,"RZE");}
    @Test void replacesRolesAndBranchesAtomicallyAndAuditsOnce(){UserBranchAccess old=new UserBranchAccess(target,trb);when(assignments.findAllByUserIdOrderByBranchNameAsc(targetId)).thenReturn(List.of(old));when(branches.findAllById(Set.of(rze.getId()))).thenReturn(List.of(rze));var result=service.updateAccess(targetId,new UpdateUserAccessRequest(Set.of(UserRole.SALES,UserRole.CASHIER),Set.of(rze.getId())));assertThat(result.roles()).containsExactlyInAnyOrder(UserRole.SALES,UserRole.CASHIER);assertThat(result.assignedBranches()).extracting(row->row.id()).containsExactly(rze.getId());verify(assignments).deleteAllByUserId(targetId);verify(assignments).saveAll(argThat(rows->((Collection<?>)rows).size()==1));verify(audit).record(eq(organizationId),isNull(),eq(AuditEntityType.USER),eq(targetId),eq(AuditAction.ACCESS_UPDATE),anyMap());}
    @Test void selfAccessUpdateIsRejectedBeforeMutation(){when(users.findByIdForUpdate(actorId)).thenReturn(Optional.of(actor));assertThatThrownBy(()->service.updateAccess(actorId,new UpdateUserAccessRequest(Set.of(UserRole.ORG_ADMIN),Set.of()))).isInstanceOf(UserAccessConflictException.class).hasMessageContaining("Kendi");verifyNoInteractions(audit);verify(assignments,never()).deleteAllByUserId(any());}
    @Test void selfDeactivationIsRejected(){when(users.findByIdForUpdate(actorId)).thenReturn(Optional.of(actor));assertThatThrownBy(()->service.updateActive(actorId,false)).isInstanceOf(UserAccessConflictException.class);assertThat(actor.isActive()).isTrue();verifyNoInteractions(audit);}
    @Test void soleActiveAdminCannotLoseRoleOrBeDeactivated(){target=user(targetId,Set.of(UserRole.ORG_ADMIN));when(users.findByIdForUpdate(targetId)).thenReturn(Optional.of(target));when(users.countActiveOrganizationAdmins(organizationId)).thenReturn(1L);assertThatThrownBy(()->service.updateAccess(targetId,new UpdateUserAccessRequest(Set.of(UserRole.SALES),Set.of()))).isInstanceOf(UserAccessConflictException.class).hasMessageContaining("en az bir");assertThatThrownBy(()->service.updateActive(targetId,false)).isInstanceOf(UserAccessConflictException.class).hasMessageContaining("en az bir");verifyNoInteractions(audit);}
    @Test void oneOfTwoAdminsMayBeDeactivated(){target=user(targetId,Set.of(UserRole.ORG_ADMIN));when(users.findByIdForUpdate(targetId)).thenReturn(Optional.of(target));when(users.countActiveOrganizationAdmins(organizationId)).thenReturn(2L);service.updateActive(targetId,false);assertThat(target.isActive()).isFalse();verify(audit).record(eq(organizationId),isNull(),eq(AuditEntityType.USER),eq(targetId),eq(AuditAction.DEACTIVATE),anyMap());}
    @Test void crossTenantBranchIsForbiddenAndInactiveNewBranchConflicts(){Organization other=mock(Organization.class);Company otherCompany=mock(Company.class);Branch foreign=mock(Branch.class);when(other.getId()).thenReturn(UUID.randomUUID());when(otherCompany.getOrganization()).thenReturn(other);when(foreign.getId()).thenReturn(UUID.randomUUID());when(foreign.getCompany()).thenReturn(otherCompany);when(branches.findAllById(Set.of(foreign.getId()))).thenReturn(List.of(foreign));assertThatThrownBy(()->service.updateAccess(targetId,new UpdateUserAccessRequest(Set.of(UserRole.SALES),Set.of(foreign.getId())))).isInstanceOf(AccessDeniedException.class);Branch inactive=branch(false,"OLD");when(branches.findAllById(Set.of(inactive.getId()))).thenReturn(List.of(inactive));assertThatThrownBy(()->service.updateAccess(targetId,new UpdateUserAccessRequest(Set.of(UserRole.SALES),Set.of(inactive.getId())))).isInstanceOf(UserAccessConflictException.class);verifyNoInteractions(audit);}
    private AppUser user(UUID id,Set<UserRole> roles){AppUser u=new AppUser(organization,"USER",null,"hash","Test","User",roles);ReflectionTestUtils.setField(u,"id",id);ReflectionTestUtils.setField(u,"active",true);return u;}
    private Branch branch(boolean active,String code){Branch b=mock(Branch.class);Company c=mock(Company.class);when(b.getId()).thenReturn(UUID.randomUUID());when(b.getCode()).thenReturn(code);when(b.getName()).thenReturn(code);when(b.isActive()).thenReturn(active);when(b.getCompany()).thenReturn(c);when(c.isActive()).thenReturn(true);when(c.getOrganization()).thenReturn(organization);return b;}
}
