package com.halerp.backend.onboarding.application;

import com.halerp.backend.onboarding.api.dto.ImportBatchResponse;
import org.springframework.stereotype.Service;
import java.util.UUID;

@Service
public class ImportCoordinator {
    private final ImportLifecycleService lifecycle; private final ImportChunkService chunks;
    public ImportCoordinator(ImportLifecycleService lifecycle,ImportChunkService chunks){this.lifecycle=lifecycle;this.chunks=chunks;}
    public ImportBatchResponse confirm(UUID id){
        ImportLifecycleService.BeginResult begin=lifecycle.begin(id);
        if(begin.completed())return begin.batch();
        try { while(chunks.processNext(id)>0) { } return lifecycle.complete(id); }
        catch(RuntimeException exception){ lifecycle.fail(id,safe(exception)); throw exception; }
    }
    private static String safe(RuntimeException exception){String value=exception.getMessage();return value==null||value.isBlank()?"İçe aktarma tamamlanamadı.":value;}
}
