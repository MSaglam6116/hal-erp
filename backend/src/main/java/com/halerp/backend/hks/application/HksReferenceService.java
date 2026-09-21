package com.halerp.backend.hks.application;

import com.halerp.backend.hks.api.dto.*;
import com.halerp.backend.hks.application.port.HksReferenceGateway;
import com.halerp.backend.hks.domain.HksReferenceSyncState;
import com.halerp.backend.hks.integration.contract.HksOperation;
import com.halerp.backend.hks.integration.contract.HksOperationClassification;
import com.halerp.backend.hks.integration.soap.HksIntegrationException;
import com.halerp.backend.hks.persistence.*;
import com.halerp.backend.shared.security.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class HksReferenceService {
    private final HksReferenceGateway gateway;
    private final HksReferenceCacheWriter writer;
    private final HksReferenceEntryRepository entryRepository;
    private final HksReferenceSyncStateRepository stateRepository;
    private final HksAccountRepository accountRepository;
    private final CurrentUser currentUser;

    public HksReferenceService(HksReferenceGateway gateway, HksReferenceCacheWriter writer,
            HksReferenceEntryRepository entryRepository, HksReferenceSyncStateRepository stateRepository,
            HksAccountRepository accountRepository, CurrentUser currentUser) {
        this.gateway = gateway;
        this.writer = writer;
        this.entryRepository = entryRepository;
        this.stateRepository = stateRepository;
        this.accountRepository = accountRepository;
        this.currentUser = currentUser;
    }

    public HksReferenceSyncResponse sync(UUID accountId, String dataset, Map<String, String> criteria) {
        HksOperation operation;
        try { operation = operation(dataset); }
        catch (IllegalArgumentException exception) { throw new HksInvalidRequestException(exception.getMessage()); }
        requireAccount(accountId);
        String criteriaKey = criteriaKey(criteria);
        String parent = parent(criteria);
        try {
            List<HksReferenceGateway.ReferenceEntry> entries = gateway.fetch(
                    new HksReferenceGateway.ReferenceQuery(accountId, dataset, criteria));
            writer.success(accountId, dataset, criteriaKey, parent, operation.operationName(), entries);
        } catch (HksIntegrationException exception) {
            writer.failure(accountId, dataset, criteriaKey, exception.category().name(),
                    exception.remoteCodes().isEmpty() ? null : exception.remoteCodes().getFirst());
        } catch (IllegalArgumentException exception) { throw new HksInvalidRequestException(exception.getMessage()); }
        return get(accountId, dataset, criteria);
    }

    @Transactional(readOnly = true)
    public HksReferenceSyncResponse get(UUID accountId, String dataset, Map<String, String> criteria) {
        try { operation(dataset); }
        catch (IllegalArgumentException exception) { throw new HksInvalidRequestException(exception.getMessage()); }
        requireAccount(accountId);
        UUID organizationId = currentUser.organizationId();
        String key = criteriaKey(criteria);
        String parent = parent(criteria);
        HksReferenceSyncState state = stateRepository
                .findByOrganizationIdAndAccountIdAndDatasetAndCriteriaKey(organizationId, accountId, dataset, key)
                .orElse(null);
        List<HksReferenceEntryResponse> entries = entryRepository
                .findAllByOrganizationIdAndAccountIdAndDatasetAndParentExternalIdOrderByDisplayNameAscExternalIdAsc(
                        organizationId, accountId, dataset, parent).stream()
                .map(entry -> new HksReferenceEntryResponse(entry.getId(), entry.getDataset(), entry.getExternalId(),
                        emptyToNull(entry.getParentExternalId()), entry.getCode(), entry.getDisplayName(),
                        entry.isCurrentlyObserved(), entry.getFirstSeenAt(), entry.getLastSeenAt())).toList();
        if (state == null) return new HksReferenceSyncResponse(dataset, key,
                com.halerp.backend.hks.domain.HksReferenceSyncStatus.NEVER_SYNCED,
                null, null, null, null, entries.size(), entries);
        return new HksReferenceSyncResponse(dataset, key, state.getStatus(), state.getLastAttemptAt(),
                state.getLastSuccessfulSyncAt(), state.getLastFailureCategory(), state.getLastRemoteErrorCode(),
                state.getCachedEntryCount(), entries);
    }

    private HksOperation operation(String dataset) {
        return HksOperation.byDataset(dataset)
                .filter(value -> value.classification() == HksOperationClassification.REFERENCE)
                .orElseThrow(() -> new IllegalArgumentException("Unknown HKS reference dataset"));
    }
    private void requireAccount(UUID accountId) {
        if (!accountRepository.existsByIdAndOrganizationId(accountId, currentUser.organizationId())) {
            throw new HksResourceNotFoundException();
        }
    }
    private static String criteriaKey(Map<String, String> criteria) {
        if (criteria == null || criteria.isEmpty()) return "";
        return new TreeMap<>(criteria).entrySet().stream()
                .map(entry -> entry.getKey() + "=" + entry.getValue()).reduce((a, b) -> a + "&" + b).orElse("");
    }
    private static String parent(Map<String, String> criteria) {
        if (criteria == null) return "";
        for (String key : List.of("IlId", "IlceId", "UrunId")) {
            if (criteria.get(key) != null) return criteria.get(key);
        }
        return "";
    }
    private static String emptyToNull(String value) { return value == null || value.isEmpty() ? null : value; }
}
