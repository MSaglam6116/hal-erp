package com.halerp.backend.hks.application;

import com.halerp.backend.hks.api.dto.HksWorkplaceMappingResponse;
import com.halerp.backend.hks.application.port.HksQueryGateway;
import com.halerp.backend.hks.integration.soap.HksIntegrationException;
import com.halerp.backend.hks.integration.soap.HksFailureCategory;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.UUID;

@Service
public class HksWorkplaceVerificationService {
    private final HksWorkplaceMappingService mappingService;
    private final HksQueryGateway queryGateway;
    public HksWorkplaceVerificationService(HksWorkplaceMappingService mappingService,
                                           HksQueryGateway queryGateway) {
        this.mappingService = mappingService; this.queryGateway = queryGateway;
    }

    public HksWorkplaceMappingResponse verify(UUID mappingId, String legalIdentifier) {
        HksWorkplaceMappingService.VerificationTarget target = mappingService.verificationTarget(mappingId);
        HksReadQueryType queryType = switch (normalize(target.externalWorkplaceType())) {
            case "HAL_ICI_ISYERI", "HALICIISYERI" -> HksReadQueryType.HAL_WORKPLACES;
            case "DEPO", "DEPOLAR" -> HksReadQueryType.DEPOTS;
            case "SUBE", "SUBELER" -> HksReadQueryType.BRANCHES;
            default -> throw new IllegalArgumentException("Unsupported HKS workplace type for remote verification");
        };
        HksQueryGateway.QueryResult result = queryGateway.query(new HksQueryGateway.QueryRequest(
                target.accountId(), queryType.operation().operationName(),
                Map.of("TcKimlikVergiNo", legalIdentifier.trim())));
        if (result.truncated()) {
            throw new HksIntegrationException(HksFailureCategory.DATA_QUALITY_ERROR,
                    "HKS workplace verification requires a complete response");
        }
        String remoteName = null;
        boolean observed = false;
        for (HksQueryGateway.QueryRow row : result.rows()) {
            HksQueryGateway.QueryValue id = row.values().get("Id");
            if (id != null && id.presence() == HksQueryGateway.ValuePresence.VALUE
                    && target.externalId().equals(id.lexicalValue())) {
                observed = true;
                remoteName = first(row, "IsyeriAdi", "DepoAdi", "SubeAdi");
                break;
            }
        }
        return mappingService.recordRemoteVerification(mappingId, observed, remoteName);
    }

    private static String first(HksQueryGateway.QueryRow row, String... names) {
        for (String name : names) {
            HksQueryGateway.QueryValue value = row.values().get(name);
            if (value != null && value.presence() == HksQueryGateway.ValuePresence.VALUE) return value.lexicalValue();
        }
        return null;
    }
    private static String normalize(String value) {
        return value.toUpperCase(java.util.Locale.ROOT).replace('-', '_').replace(' ', '_');
    }
}
