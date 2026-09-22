package com.halerp.backend.hks.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.AuditAction;
import com.halerp.backend.audit.domain.AuditEntityType;
import com.halerp.backend.shared.security.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.UUID;

@Service
public class HksReadAuditService {
    private final AuditService auditService;
    private final CurrentUser currentUser;
    public HksReadAuditService(AuditService auditService, CurrentUser currentUser) {
        this.auditService = auditService;
        this.currentUser = currentUser;
    }
    @Transactional
    public void record(UUID accountId, String operation, int resultCount) {
        auditService.record(currentUser.organizationId(), null, AuditEntityType.HKS_ACCOUNT, accountId,
                AuditAction.QUERY, Map.of("operation", operation, "resultCount", resultCount));
    }
}
