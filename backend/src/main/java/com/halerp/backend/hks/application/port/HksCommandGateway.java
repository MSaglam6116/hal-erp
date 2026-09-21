package com.halerp.backend.hks.application.port;

import java.util.Map;
import java.util.UUID;

/**
 * HAL-owned future write port. It has no Phase 1 implementation, bean, controller, worker or caller.
 * Phase 4 must invoke it only behind the outbox/reconciliation lifecycle.
 */
public interface HksCommandGateway {
    CommandResult submit(CommandRequest request);

    record CommandRequest(UUID accountId, UUID localNotificationId, String commandType,
                          String idempotencyKey, Map<String, String> values) {
        public CommandRequest { values = values == null ? Map.of() : Map.copyOf(values); }
    }
    record CommandResult(String externalUniqueId, String externalKunyeNumber, String outcomeCode) {}
}
