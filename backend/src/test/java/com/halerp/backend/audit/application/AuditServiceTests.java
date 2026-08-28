package com.halerp.backend.audit.application;

import com.halerp.backend.audit.domain.*;
import com.halerp.backend.audit.persistence.AuditEventRepository;
import com.halerp.backend.organization.domain.*;
import com.halerp.backend.shared.security.CurrentUser;
import com.halerp.backend.user.domain.AppUser;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.util.Map;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class AuditServiceTests {
    private final AuditEventRepository repository = mock(AuditEventRepository.class);
    private final CurrentUser currentUser = mock(CurrentUser.class);
    private final EntityManager entityManager = mock(EntityManager.class);
    private final AuditService service = new AuditService(repository, currentUser, entityManager);

    @Test
    void recordsAuthenticatedActorOrganizationAndSafeMetadata() {
        UUID organizationId = UUID.randomUUID(); UUID branchId = UUID.randomUUID();
        UUID actorId = UUID.randomUUID(); UUID entityId = UUID.randomUUID();
        Organization organization = mock(Organization.class); Branch branch = mock(Branch.class);
        AppUser actor = mock(AppUser.class);
        when(currentUser.organizationId()).thenReturn(organizationId); when(currentUser.userId()).thenReturn(actorId);
        when(entityManager.getReference(Organization.class, organizationId)).thenReturn(organization);
        when(entityManager.getReference(Branch.class, branchId)).thenReturn(branch);
        when(entityManager.getReference(AppUser.class, actorId)).thenReturn(actor);

        service.record(organizationId, branchId, AuditEntityType.SALE, entityId, AuditAction.COMPLETE,
                Map.of("fromStatus", "DRAFT", "toStatus", "COMPLETED", "amount", new BigDecimal("12.30")));

        ArgumentCaptor<AuditEvent> event = ArgumentCaptor.forClass(AuditEvent.class);
        verify(repository).save(event.capture());
        assertThat(event.getValue().getOrganization()).isSameAs(organization);
        assertThat(event.getValue().getBranch()).isSameAs(branch);
        assertThat(event.getValue().getActorUser()).isSameAs(actor);
        assertThat(event.getValue().getEntityType()).isEqualTo(AuditEntityType.SALE);
        assertThat(event.getValue().getEntityId()).isEqualTo(entityId);
        assertThat(event.getValue().getAction()).isEqualTo(AuditAction.COMPLETE);
        assertThat(event.getValue().getMetadata()).containsEntry("fromStatus", "DRAFT")
                .containsEntry("amount", new BigDecimal("12.30"));
    }

    @Test
    void rejectsUnknownKeysComplexValuesAndCrossOrganizationContext() {
        UUID organizationId = UUID.randomUUID(); when(currentUser.organizationId()).thenReturn(organizationId);
        assertThatThrownBy(() -> service.record(organizationId, null, AuditEntityType.USER, UUID.randomUUID(),
                AuditAction.UPDATE, Map.of("password", "secret"))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.record(organizationId, null, AuditEntityType.USER, UUID.randomUUID(),
                AuditAction.UPDATE, Map.of("username", new Object()))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.record(UUID.randomUUID(), null, AuditEntityType.USER, UUID.randomUUID(),
                AuditAction.UPDATE, Map.of())).isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(repository);
    }

    @Test
    void persistenceFailureIsNotSwallowed() {
        UUID organizationId = UUID.randomUUID(); UUID actorId = UUID.randomUUID();
        when(currentUser.organizationId()).thenReturn(organizationId); when(currentUser.userId()).thenReturn(actorId);
        when(entityManager.getReference(eq(Organization.class), eq(organizationId))).thenReturn(mock(Organization.class));
        when(entityManager.getReference(eq(AppUser.class), eq(actorId))).thenReturn(mock(AppUser.class));
        when(repository.save(any())).thenThrow(new IllegalStateException("persistence failed"));
        assertThatThrownBy(() -> service.record(organizationId, null, AuditEntityType.SALE, UUID.randomUUID(),
                AuditAction.CREATE, Map.of())).isInstanceOf(IllegalStateException.class);
    }

    @Test void acceptsChangedFieldNamesWithoutSensitiveValues() {
        assertThat(AuditService.safeMetadata(Map.of("changedFields", List.of("name", "phone"))))
                .containsEntry("changedFields", List.of("name", "phone"));
    }
}
