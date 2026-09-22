package com.halerp.backend.hks.application;

import com.halerp.backend.hks.api.dto.HksConnectionHealthResponse;
import com.halerp.backend.hks.application.port.HksReferenceGateway;
import com.halerp.backend.hks.integration.soap.HksIntegrationException;
import com.halerp.backend.hks.persistence.HksAccountRepository;
import com.halerp.backend.shared.security.CurrentUser;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.UUID;

@Service
public class HksConnectionHealthService {
    private final HksReferenceGateway gateway;
    private final HksHealthStateWriter writer;
    private final HksAccountRepository accountRepository;
    private final CurrentUser currentUser;
    public HksConnectionHealthService(HksReferenceGateway gateway, HksHealthStateWriter writer,
            HksAccountRepository accountRepository, CurrentUser currentUser) {
        this.gateway = gateway; this.writer = writer; this.accountRepository = accountRepository; this.currentUser = currentUser;
    }

    public HksConnectionHealthResponse check(UUID accountId) {
        if (!accountRepository.existsByIdAndOrganizationId(accountId, currentUser.organizationId())) {
            throw new HksResourceNotFoundException();
        }
        long started = System.nanoTime();
        try {
            // Notification types is one of the lowest-risk, non-mutating reference operations.
            gateway.fetch(new HksReferenceGateway.ReferenceQuery(accountId, "BILDIRIM_TURLERI", Map.of()));
            return writer.record(accountId, true, elapsedMillis(started), null, null);
        } catch (HksIntegrationException exception) {
            String code = exception.remoteCodes().isEmpty() ? null : exception.remoteCodes().getFirst();
            return writer.record(accountId, false, elapsedMillis(started), exception.category().name(), code);
        }
    }
    private static long elapsedMillis(long started) { return (System.nanoTime() - started) / 1_000_000L; }
}
