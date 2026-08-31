package com.halerp.backend.onboarding.application;

import com.halerp.backend.onboarding.api.dto.ImportBatchResponse;
import org.springframework.stereotype.Service;
import java.util.UUID;

@Service
public class ImportCoordinator {
    private final ImportLifecycleService lifecycle; private final ImportChunkService chunks;
    public ImportCoordinator(ImportLifecycleService lifecycle,ImportChunkService chunks){this.lifecycle=lifecycle;this.chunks=chunks;}
    public ImportBatchResponse confirm(UUID id){
        lifecycle.begin(id);
        try { while(chunks.processNext(id)>0) { } lifecycle.complete(id); }
        catch(RuntimeException exception){ lifecycle.fail(id,safe(exception)); throw exception; }
        return ImportBatchService.response(lifecycle.result(id));
    }
    private static String safe(RuntimeException exception){String value=exception.getMessage();return value==null||value.isBlank()?"İçe aktarma tamamlanamadı.":value;}
}
