package com.halerp.backend.hks.application;

import com.halerp.backend.hks.api.dto.*;
import com.halerp.backend.hks.application.port.HksQueryGateway;
import com.halerp.backend.hks.integration.soap.HksTransportProperties;
import com.halerp.backend.hks.persistence.HksAccountRepository;
import com.halerp.backend.shared.security.CurrentUser;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.temporal.Temporal;
import java.util.*;

@Service
public class HksReadQueryService {
    private final HksQueryGateway gateway;
    private final HksAccountRepository accountRepository;
    private final CurrentUser currentUser;
    private final HksReadAuditService auditService;
    private final HksTransportProperties properties;

    public HksReadQueryService(HksQueryGateway gateway, HksAccountRepository accountRepository,
            CurrentUser currentUser, HksReadAuditService auditService, HksTransportProperties properties) {
        this.gateway = gateway;
        this.accountRepository = accountRepository;
        this.currentUser = currentUser;
        this.auditService = auditService;
        this.properties = properties;
    }

    public HksReadQueryResponse query(UUID accountId, HksReadQueryType type, Map<String, String> criteria) {
        UUID organizationId = currentUser.organizationId();
        if (!accountRepository.existsByIdAndOrganizationId(accountId, organizationId)) throw new HksResourceNotFoundException();
        Map<String, String> safeCriteria = criteria == null ? Map.of() : criteria;
        HksQueryGateway.QueryResult result;
        try {
            validate(type, safeCriteria);
            result = gateway.query(new HksQueryGateway.QueryRequest(
                    accountId, type.operation().operationName(), safeCriteria));
        } catch (IllegalArgumentException exception) {
            throw new HksInvalidRequestException(exception.getMessage());
        }
        auditService.record(accountId, type.operation().operationName(), result.rows().size());
        List<HksQueryRowResponse> rows = result.rows().stream().map(row -> {
            Map<String, HksQueryValueResponse> values = new LinkedHashMap<>();
            row.values().forEach((name, value) -> values.put(name,
                    new HksQueryValueResponse(value.presence(), value.lexicalValue(), value.decimalValue())));
            return new HksQueryRowResponse(row.externalIdentity(), values);
        }).toList();
        return new HksReadQueryResponse(type, true, result.truncated(), result.remoteErrorCodes(), rows);
    }

    private void validate(HksReadQueryType type, Map<String, String> criteria) {
        switch (type) {
            case REGISTERED_PERSON -> {
                String identifiers = criteria.get("TcKimlikVergiNolar");
                if (identifiers == null || identifiers.isBlank()) throw new IllegalArgumentException("Person identifiers are required");
                long count = Arrays.stream(identifiers.split(",")).filter(value -> !value.isBlank()).count();
                if (count > properties.getMaxPersonIdentifiers()) throw new IllegalArgumentException("Too many person identifiers");
            }
            case REFERENCE_KUNYES, OUTGOING_NOTIFICATIONS, INCOMING_NOTIFICATIONS -> {
                boolean strongIdentity = present(criteria, "KunyeNo") || present(criteria, "UniqueId");
                if (!strongIdentity) requireBoundedRange(criteria);
            }
            case BULK_KUNYE -> {
                if (!present(criteria, "BildirimTarihi") || (!present(criteria, "AracPlakaNo") && !present(criteria, "BelgeNo"))) {
                    throw new IllegalArgumentException("Bulk künye lookup requires a notification date and vehicle plate or document number");
                }
            }
            case NOTIFICATION_LABEL -> {
                if (!present(criteria, "BildirimTarihi") && !present(criteria, "MalinSahibiTcKimlikNo")) {
                    throw new IllegalArgumentException("Notification label lookup requires a bounded identifier or date");
                }
            }
            case HAL_WORKPLACES, DEPOTS, BRANCHES -> {
                if (!present(criteria, "TcKimlikVergiNo")) throw new IllegalArgumentException("Workplace lookup requires an explicit legal identifier");
            }
        }
    }

    private void requireBoundedRange(Map<String, String> criteria) {
        String from = criteria.get("BaslangicTarihi");
        String to = criteria.get("BitisTarihi");
        if (from == null || to == null) throw new IllegalArgumentException("A bounded HKS date range is required");
        Temporal start = parse(from);
        Temporal end = parse(to);
        Duration duration;
        if (start instanceof OffsetDateTime a && end instanceof OffsetDateTime b) duration = Duration.between(a, b);
        else if (start instanceof LocalDateTime a && end instanceof LocalDateTime b) duration = Duration.between(a, b);
        else throw new IllegalArgumentException("HKS range endpoints must use the same timezone form");
        if (duration.isNegative() || duration.compareTo(Duration.ofDays(properties.getMaxQueryWindowDays())) > 0) {
            throw new IllegalArgumentException("HKS query range exceeds the configured maximum");
        }
    }
    private static Temporal parse(String value) {
        try {
            if (value.endsWith("Z") || value.matches(".*[+-]\\d{2}:\\d{2}$")) return OffsetDateTime.parse(value);
            return LocalDateTime.parse(value);
        } catch (RuntimeException exception) { throw new IllegalArgumentException("HKS dates must use ISO date-time format"); }
    }
    private static boolean present(Map<String, String> criteria, String key) {
        String value = criteria.get(key);
        return value != null && !value.isBlank();
    }
}
