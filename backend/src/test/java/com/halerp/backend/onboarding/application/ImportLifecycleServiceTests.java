package com.halerp.backend.onboarding.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.onboarding.domain.*;
import com.halerp.backend.onboarding.persistence.*;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.shared.security.CurrentUser;
import com.halerp.backend.user.domain.AppUser;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class ImportLifecycleServiceTests {
    private final ImportBatchRepository batches = mock(ImportBatchRepository.class);
    private final ImportRowRepository rows = mock(ImportRowRepository.class);
    private final CurrentUser current = mock(CurrentUser.class);
    private final AuditService audit = mock(AuditService.class);
    private final ImportLifecycleService service = new ImportLifecycleService(batches, rows, current, audit);

    @Test void failedHeaderCountersAreReconciledFromCommittedRowTruthAndResumePreservesThem() {
        UUID organizationId = UUID.randomUUID(); UUID batchId = UUID.randomUUID();
        ImportBatch batch = importingBatch(organizationId, batchId, 4);
        when(current.organizationId()).thenReturn(organizationId);
        when(batches.findOwnedForUpdate(batchId, organizationId)).thenReturn(Optional.of(batch));
        when(rows.countByBatchIdAndResult(batchId, ImportRowResult.IMPORTED)).thenReturn(1L);
        when(rows.countByBatchIdAndResultIn(batchId,
                List.of(ImportRowResult.SKIPPED, ImportRowResult.MATCHED_EXISTING))).thenReturn(2L);

        service.fail(batchId, "local interruption");

        assertThat(batch.getStatus()).isEqualTo(ImportBatchStatus.FAILED);
        assertThat(batch.getImportedRowCount()).isEqualTo(1);
        assertThat(batch.getSkippedRowCount()).isEqualTo(2);
        ImportLifecycleService.BeginResult resumed = service.begin(batchId);
        assertThat(resumed.completed()).isFalse();
        assertThat(batch.getStatus()).isEqualTo(ImportBatchStatus.IMPORTING);
        assertThat(batch.getImportedRowCount()).isEqualTo(1);
        assertThat(batch.getSkippedRowCount()).isEqualTo(2);
    }

    @Test void completedBatchConfirmRetryReturnsTheExistingResultWithoutMutation() {
        UUID organizationId = UUID.randomUUID(); UUID batchId = UUID.randomUUID();
        ImportBatch batch = importingBatch(organizationId, batchId, 1);
        batch.complete(1, 0);
        when(current.organizationId()).thenReturn(organizationId);
        when(batches.findOwnedForUpdate(batchId, organizationId)).thenReturn(Optional.of(batch));

        ImportLifecycleService.BeginResult result = service.begin(batchId);

        assertThat(result.completed()).isTrue();
        assertThat(result.batch().importedRowCount()).isEqualTo(1);
        verify(batches, never()).saveAndFlush(any());
        verifyNoInteractions(audit);
    }

    private static ImportBatch importingBatch(UUID organizationId, UUID batchId, int total) {
        Organization organization = mock(Organization.class); AppUser actor = mock(AppUser.class);
        when(organization.getId()).thenReturn(organizationId);
        when(actor.getId()).thenReturn(UUID.randomUUID()); when(actor.getUsername()).thenReturn("admin");
        ImportBatch batch = new ImportBatch(organization, ImportType.CUSTOMER, "customers.csv", null, actor);
        ReflectionTestUtils.setField(batch, "id", batchId);
        batch.validated(total, total, 0); batch.beginImport();
        return batch;
    }
}
