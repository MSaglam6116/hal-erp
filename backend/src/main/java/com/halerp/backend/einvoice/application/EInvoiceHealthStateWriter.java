package com.halerp.backend.einvoice.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.AuditAction;
import com.halerp.backend.audit.domain.AuditEntityType;
import com.halerp.backend.einvoice.api.dto.EInvoiceConnectionTestResponse;
import com.halerp.backend.einvoice.domain.EInvoiceAccount;
import com.halerp.backend.einvoice.persistence.EInvoiceAccountRepository;
import com.halerp.backend.shared.security.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Service
public class EInvoiceHealthStateWriter {
    private final EInvoiceAccountRepository repository;
    private final CurrentUser currentUser;
    private final AuditService auditService;
    public EInvoiceHealthStateWriter(EInvoiceAccountRepository repository, CurrentUser currentUser,
                                     AuditService auditService) {
        this.repository = repository; this.currentUser = currentUser; this.auditService = auditService;
    }

    @Transactional
    public EInvoiceConnectionTestResponse record(UUID accountId, boolean healthy, Long latencyMs,
                                                 String category, String code) {
        UUID organizationId = currentUser.organizationId();
        EInvoiceAccount account = repository.findByIdForUpdate(accountId, organizationId)
                .orElseThrow(EInvoiceResourceNotFoundException::new);
        Instant now = Instant.now();
        account.recordHealth(healthy, now, latencyMs, category, code);
        repository.save(account);
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("healthStatus", account.getHealthStatus());
        if (latencyMs != null) metadata.put("latencyMs", latencyMs);
        if (category != null) metadata.put("failureCategory", category);
        auditService.record(organizationId, null, AuditEntityType.EINVOICE_ACCOUNT, accountId,
                AuditAction.VERIFY, metadata);
        return new EInvoiceConnectionTestResponse(accountId, account.getHealthStatus(), now,
                account.getLastHealthErrorCategory(), account.getLastHealthErrorCode(), latencyMs);
    }
}
