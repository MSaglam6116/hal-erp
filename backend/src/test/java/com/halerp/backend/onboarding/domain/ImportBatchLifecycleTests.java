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
}
