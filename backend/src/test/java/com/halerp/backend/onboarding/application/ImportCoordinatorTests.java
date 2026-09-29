package com.halerp.backend.onboarding.application;

import com.halerp.backend.onboarding.api.dto.ImportBatchResponse;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class ImportCoordinatorTests {
    @Test
    void returnsResponseCreatedByTransactionalCompletion() {
        ImportLifecycleService lifecycle = mock(ImportLifecycleService.class);
        ImportChunkService chunks = mock(ImportChunkService.class);
        ImportBatchResponse completed = mock(ImportBatchResponse.class);
        UUID id = UUID.randomUUID();
        when(lifecycle.begin(id)).thenReturn(new ImportLifecycleService.BeginResult(false, mock(ImportBatchResponse.class)));
        when(chunks.processNext(id)).thenReturn(1, 0);
        when(lifecycle.complete(id)).thenReturn(completed);

        ImportBatchResponse actual = new ImportCoordinator(lifecycle, chunks).confirm(id);

        assertThat(actual).isSameAs(completed);
        verify(lifecycle).begin(id);
        verify(chunks, times(2)).processNext(id);
        verify(lifecycle).complete(id);
    }

    @Test
    void failureKeepsTheSameBatchIdentityForPersistedProgressAndResume() {
        ImportLifecycleService lifecycle = mock(ImportLifecycleService.class);
        ImportChunkService chunks = mock(ImportChunkService.class);
        UUID id = UUID.randomUUID();
        when(lifecycle.begin(id)).thenReturn(new ImportLifecycleService.BeginResult(false, mock(ImportBatchResponse.class)));
        when(chunks.processNext(id)).thenReturn(100).thenThrow(new OnboardingImportException("chunk failed"));

        assertThat(org.assertj.core.api.Assertions.catchThrowable(
                () -> new ImportCoordinator(lifecycle, chunks).confirm(id)))
                .isInstanceOf(OnboardingImportException.class);

        verify(lifecycle).fail(id, "chunk failed");
        verify(lifecycle, never()).complete(id);
    }

    @Test
    void completedRetryIsAnIdempotentNoOp() {
        ImportLifecycleService lifecycle = mock(ImportLifecycleService.class);
        ImportChunkService chunks = mock(ImportChunkService.class);
        UUID id = UUID.randomUUID(); ImportBatchResponse completed = mock(ImportBatchResponse.class);
        when(lifecycle.begin(id)).thenReturn(new ImportLifecycleService.BeginResult(true, completed));
        assertThat(new ImportCoordinator(lifecycle, chunks).confirm(id)).isSameAs(completed);
        verifyNoInteractions(chunks);
    }
}
