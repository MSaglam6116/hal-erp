package com.halerp.backend.onboarding.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.*;
import com.halerp.backend.onboarding.api.dto.ImportBatchResponse;
import com.halerp.backend.onboarding.domain.*;
import com.halerp.backend.onboarding.persistence.*;
import com.halerp.backend.shared.security.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

import java.util.Map;
import java.util.UUID;

@Service
public class ImportLifecycleService {
    private final ImportBatchRepository batches; private final ImportRowRepository rows;
    private final CurrentUser current; private final AuditService audit;
    public ImportLifecycleService(ImportBatchRepository batches, ImportRowRepository rows, CurrentUser current, AuditService audit) {
        this.batches=batches; this.rows=rows; this.current=current; this.audit=audit;
    }
    @Transactional
    public void begin(UUID id) {
        ImportBatch batch=locked(id);
        try { batch.beginImport(); }
        catch (IllegalStateException exception) { throw new OnboardingImportException("Paket içe aktarma için hazır değil."); }
        batches.saveAndFlush(batch);
        audit.record(current.organizationId(),null,AuditEntityType.IMPORT_BATCH,id,AuditAction.CONFIRM,Map.of("batchId",id,"importType",batch.getImportType()));
    }
    @Transactional
    public ImportBatchResponse complete(UUID id) {
        ImportBatch batch=locked(id);
        int imported=Math.toIntExact(rows.countByBatchIdAndResult(id,ImportRowResult.IMPORTED));
        int skipped=Math.toIntExact(rows.countByBatchIdAndResultIn(id,java.util.List.of(ImportRowResult.SKIPPED,ImportRowResult.MATCHED_EXISTING)));
        batch.complete(imported,skipped); batches.saveAndFlush(batch);
        audit.record(current.organizationId(),null,AuditEntityType.IMPORT_BATCH,id,AuditAction.IMPORT,
                Map.of("batchId",id,"importType",batch.getImportType(),"importedRowCount",imported,"skippedRowCount",skipped,"result","COMPLETED"));
        return ImportBatchService.response(batch);
    }
    @Transactional(propagation=Propagation.REQUIRES_NEW)
    public void fail(UUID id,String message) {
        ImportBatch batch=locked(id); batch.fail(message); batches.saveAndFlush(batch);
    }
    private ImportBatch locked(UUID id){return batches.findOwnedForUpdate(id,current.organizationId()).orElseThrow(()->new OnboardingImportException("İçe aktarma paketi bulunamadı."));}
}
