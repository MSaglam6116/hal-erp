package com.halerp.backend.audit.application;

import com.halerp.backend.audit.domain.*;
import com.halerp.backend.audit.persistence.AuditEventRepository;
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
    private final AuditQueryService service = new AuditQueryService(repository, currentUser);

    @Test
    void enforcesAuthenticatedOrganizationFiltersBoundsAndStableOrdering() {
        UUID organizationId = UUID.randomUUID(); UUID branchId = UUID.randomUUID(); UUID entityId = UUID.randomUUID();
        Instant from = Instant.parse("2026-01-01T00:00:00Z"); Instant to = Instant.parse("2026-02-01T00:00:00Z");
        when(currentUser.organizationId()).thenReturn(organizationId);
        when(repository.search(any(), any(), any(), any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(Page.empty());

        service.search(from, to, null, " ADMIN ", branchId, AuditEntityType.SALE, entityId,
                AuditAction.CANCEL, -2, 500);

        var pageable = org.mockito.ArgumentCaptor.forClass(Pageable.class);
        verify(repository).search(eq(organizationId), eq(from), eq(to), isNull(), eq("ADMIN"), eq(branchId),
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
        verifyNoInteractions(repository);
    }
}
