package com.halerp.backend.hks.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.*;
import com.halerp.backend.hks.api.dto.HksConnectionHealthResponse;
import com.halerp.backend.hks.domain.HksAccount;
import com.halerp.backend.hks.persistence.HksAccountRepository;
import com.halerp.backend.shared.security.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Service
public class HksHealthStateWriter {
    private final HksAccountRepository repository;
    private final CurrentUser currentUser;
    private final AuditService auditService;
    public HksHealthStateWriter(HksAccountRepository repository, CurrentUser currentUser, AuditService auditService) {
        this.repository = repository; this.currentUser = currentUser; this.auditService = auditService;
    }

    @Transactional
    public HksConnectionHealthResponse record(UUID accountId, boolean healthy, Long latencyMs,
                                               String category, String code) {
        UUID organizationId = currentUser.organizationId();
        HksAccount account = repository.findByIdForUpdate(accountId, organizationId)
                .orElseThrow(HksResourceNotFoundException::new);
        Instant now = Instant.now();
        account.recordHealth(healthy, now, latencyMs, category, code);
        repository.save(account);
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("healthStatus", account.getHealthStatus());
        if (latencyMs != null) metadata.put("latencyMs", latencyMs);
        if (category != null) metadata.put("failureCategory", category);
        auditService.record(organizationId, null, AuditEntityType.HKS_ACCOUNT, accountId,
                AuditAction.VERIFY, metadata);
        return new HksConnectionHealthResponse(accountId, account.getHealthStatus(), now,
                account.getLastHealthErrorCategory(), account.getLastHealthErrorCode(), latencyMs);
    }
}
