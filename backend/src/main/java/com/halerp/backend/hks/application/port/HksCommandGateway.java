package com.halerp.backend.hks.application.port;

import com.halerp.backend.hks.domain.HksNotificationPayload;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * HAL-owned mutation port. Its production adapter permits only BildirimServisBildirimKaydet.
 */
public interface HksCommandGateway {
    CommandResult submit(CommandRequest request);

    record CommandRequest(UUID organizationId, UUID accountId, UUID localNotificationId,
                          List<HksNotificationPayload> items) {
        public CommandRequest {
            if (organizationId == null || accountId == null || localNotificationId == null) {
                throw new IllegalArgumentException("HKS command context is required");
            }
            items = items == null ? List.of() : List.copyOf(items);
            if (items.size() != 1) throw new IllegalArgumentException("Exactly one HKS notification item is required");
        }
        public static CommandRequest one(UUID organizationId, UUID accountId, UUID localNotificationId,
                                         HksNotificationPayload payload) {
            return new CommandRequest(organizationId, accountId, localNotificationId, List.of(payload));
        }
        @Override public String toString() {
            return "CommandRequest[organizationId=" + organizationId + ", accountId=" + accountId
                    + ", localNotificationId=" + localNotificationId + ", items=REDACTED]";
        }
    }
    record CommandResult(boolean businessSuccess, String processCode, List<String> remoteCodes,
                         String remoteMessageCode, String externalUniqueId, String externalKunyeNumber,
                         BigDecimal remoteRusumAmount, String responseHash, Integer httpStatus) {
        public CommandResult { remoteCodes = remoteCodes == null ? List.of() : List.copyOf(remoteCodes); }
    }
}
