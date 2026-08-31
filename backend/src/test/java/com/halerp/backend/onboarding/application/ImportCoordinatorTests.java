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
        when(chunks.processNext(id)).thenReturn(1, 0);
        when(lifecycle.complete(id)).thenReturn(completed);

        ImportBatchResponse actual = new ImportCoordinator(lifecycle, chunks).confirm(id);

        assertThat(actual).isSameAs(completed);
        verify(lifecycle).begin(id);
        verify(chunks, times(2)).processNext(id);
        verify(lifecycle).complete(id);
    }
}
