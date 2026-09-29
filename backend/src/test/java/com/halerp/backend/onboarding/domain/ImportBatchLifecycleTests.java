package com.halerp.backend.onboarding.domain;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class ImportBatchLifecycleTests {
    @Test void previewDoesNotEnterImportAndInvalidRowsBlockConfirmation(){
        ImportBatch batch=new ImportBatch(null,ImportType.PRODUCT,"products.csv",null,null);
        batch.validated(2,1,1);assertThat(batch.getStatus()).isEqualTo(ImportBatchStatus.VALIDATED);
        assertThatThrownBy(batch::beginImport).isInstanceOf(IllegalStateException.class);
        batch.recount(2,0);assertThat(batch.getStatus()).isEqualTo(ImportBatchStatus.READY);
    }
    @Test void completedAndCancelledLifecycleIsImmutable(){
        ImportBatch batch=new ImportBatch(null,ImportType.CUSTOMER,"customers.csv",null,null);
        batch.validated(1,1,0);batch.beginImport();batch.complete(1,0);
        assertThat(batch.getStatus()).isEqualTo(ImportBatchStatus.COMPLETED);
        assertThatThrownBy(batch::cancel).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(batch::beginImport).isInstanceOf(IllegalStateException.class);
    }
    @Test void failedBatchRetainsPersistedProgressAndResumesWithoutReset(){
        ImportBatch batch=new ImportBatch(null,ImportType.CUSTOMER,"customers.csv",null,null);
        batch.validated(3,3,0);batch.beginImport();batch.progress(1,1);batch.fail("interrupted",1,1);
        assertThat(batch.getStatus()).isEqualTo(ImportBatchStatus.FAILED);
        assertThat(batch.getImportedRowCount()).isEqualTo(1);
        assertThat(batch.getSkippedRowCount()).isEqualTo(1);
        batch.beginImport();
        assertThat(batch.getStatus()).isEqualTo(ImportBatchStatus.IMPORTING);
        assertThat(batch.getImportedRowCount()).isEqualTo(1);
        assertThat(batch.getSkippedRowCount()).isEqualTo(1);
    }
}
