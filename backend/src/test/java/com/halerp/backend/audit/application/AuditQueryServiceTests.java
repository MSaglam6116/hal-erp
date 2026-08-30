package com.halerp.backend.audit.application;

import com.halerp.backend.audit.domain.*;
import com.halerp.backend.audit.persistence.AuditEventRepository;
import com.halerp.backend.shared.security.AccessControlService;
import com.halerp.backend.shared.security.CurrentUser;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.*;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AuditQueryServiceTests {
    private final AuditEventRepository repository = mock(AuditEventRepository.class);
    private final CurrentUser currentUser = mock(CurrentUser.class);
    private final AccessControlService accessControl = mock(AccessControlService.class);
    private final AuditQueryService service = new AuditQueryService(repository, currentUser, accessControl);

    @Test
    void enforcesAuthenticatedOrganizationFiltersBoundsAndStableOrdering() {
        UUID organizationId = UUID.randomUUID(); UUID branchId = UUID.randomUUID(); UUID entityId = UUID.randomUUID();
        Instant from = Instant.parse("2026-01-01T00:00:00Z"); Instant to = Instant.parse("2026-02-01T00:00:00Z");
        when(currentUser.organizationId()).thenReturn(organizationId);
        when(accessControl.branchScope(branchId)).thenReturn(
                new AccessControlService.BranchScope(false, true, java.util.List.of(branchId)));
        when(repository.search(any(), anyBoolean(), anyBoolean(), anyCollection(), anyCollection(), any(), any(), any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(Page.empty());

        service.search(from, to, null, " ADMIN ", branchId, AuditEntityType.SALE, entityId,
                AuditAction.CANCEL, -2, 500);

        var pageable = org.mockito.ArgumentCaptor.forClass(Pageable.class);
        verify(repository).search(eq(organizationId), eq(false), eq(true), eq(java.util.List.of(branchId)),
                argThat(types -> types.contains(AuditEntityType.COMPANY)
                        && !types.contains(AuditEntityType.TREASURY_TRANSFER)),
                eq(from), eq(to), isNull(), eq("ADMIN"), eq(branchId),
                eq(AuditEntityType.SALE), eq(entityId), eq(AuditAction.CANCEL), pageable.capture());
        assertThat(pageable.getValue().getPageNumber()).isZero();
        assertThat(pageable.getValue().getPageSize()).isEqualTo(100);
        assertThat(pageable.getValue().getSort().getOrderFor("occurredAt").getDirection()).isEqualTo(Sort.Direction.DESC);
        assertThat(pageable.getValue().getSort().getOrderFor("id").getDirection()).isEqualTo(Sort.Direction.DESC);
    }

    @Test
    void rejectsInvertedDateRangeWithoutQuerying() {
        assertThatThrownBy(() -> service.search(Instant.parse("2026-02-01T00:00:00Z"),
                Instant.parse("2026-01-01T00:00:00Z"), null, null, null, null, null, null, 0, 25))
                .isInstanceOf(InvalidAuditFilterException.class);
        verifyNoInteractions(repository, accessControl);
    }
}
