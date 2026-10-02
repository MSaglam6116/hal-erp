package com.halerp.backend.hks.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.*;
import com.halerp.backend.hks.application.port.HksReferenceGateway;
import com.halerp.backend.hks.domain.*;
import com.halerp.backend.hks.persistence.*;
import com.halerp.backend.hks.integration.soap.HksFailureCategory;
import com.halerp.backend.shared.security.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.*;

@Service
public class HksReferenceCacheWriter {
    private final HksReferenceEntryRepository entryRepository;
    private final HksReferenceSyncStateRepository stateRepository;
    private final HksAccountRepository accountRepository;
    private final CurrentUser currentUser;
    private final AuditService auditService;

    public HksReferenceCacheWriter(HksReferenceEntryRepository entryRepository,
            HksReferenceSyncStateRepository stateRepository, HksAccountRepository accountRepository,
            CurrentUser currentUser, AuditService auditService) {
        this.entryRepository = entryRepository;
        this.stateRepository = stateRepository;
        this.accountRepository = accountRepository;
        this.currentUser = currentUser;
        this.auditService = auditService;
    }

    @Transactional
    public void success(UUID accountId, String dataset, String criteriaKey, String parentExternalId,
                        String operation, HksReferenceGateway.ReferenceResult result) {
        UUID organizationId = currentUser.organizationId();
        HksAccount account = accountRepository.findByIdAndOrganizationId(accountId, organizationId)
                .orElseThrow(HksResourceNotFoundException::new);
        if (result.truncated()) {
            failureInternal(account, dataset, criteriaKey, HksFailureCategory.DATA_QUALITY_ERROR.name(), "TRUNCATED_RESULT");
            return;
        }
        List<HksReferenceGateway.ReferenceEntry> remoteEntries = result.entries();
        List<HksReferenceEntry> existing = entryRepository
                .findAllByOrganizationIdAndAccountIdAndDatasetAndParentExternalIdOrderByDisplayNameAscExternalIdAsc(
                        organizationId, accountId, dataset, parentExternalId);
        if (remoteEntries.isEmpty() && !existing.isEmpty()) {
            failureInternal(account, dataset, criteriaKey, HksFailureCategory.DATA_QUALITY_ERROR.name(), "EMPTY_RESULT");
            return;
        }
        Instant now = Instant.now();
        Set<String> seen = new HashSet<>();
        for (HksReferenceGateway.ReferenceEntry remote : remoteEntries) {
            seen.add(remote.externalId());
            String attributes = attributes(remote.attributes());
            String hash = sha256(remote.externalId() + "\n" + nullToEmpty(remote.code()) + "\n"
                    + nullToEmpty(remote.displayName()) + "\n" + attributes);
            HksReferenceEntry entry = entryRepository
                    .findByOrganizationIdAndAccountIdAndDatasetAndExternalIdAndParentExternalId(
                            organizationId, accountId, dataset, remote.externalId(), parentExternalId)
                    .orElseGet(() -> new HksReferenceEntry(account.getOrganization(), account, dataset,
                            remote.externalId(), parentExternalId, remote.code(), remote.displayName(), attributes,
                            operation, hash, now));
            entry.observe(remote.code(), remote.displayName(), attributes, operation, hash, now);
            entryRepository.save(entry);
        }
        if (!remoteEntries.isEmpty()) {
            existing.stream().filter(entry -> !seen.contains(entry.getExternalId()))
                    .forEach(HksReferenceEntry::markNotObserved);
        }
        HksReferenceSyncState state = state(account, dataset, criteriaKey);
        state.success(now, remoteEntries.size());
        stateRepository.save(state);
        auditService.record(organizationId, null, AuditEntityType.HKS_REFERENCE_SYNC, state.getId(),
                AuditAction.SYNC, Map.of("dataset", dataset, "resultCount", remoteEntries.size(),
                        "syncStatus", state.getStatus()));
    }

    @Transactional
    public void failure(UUID accountId, String dataset, String criteriaKey, String category, String remoteCode) {
        UUID organizationId = currentUser.organizationId();
        HksAccount account = accountRepository.findByIdAndOrganizationId(accountId, organizationId)
                .orElseThrow(HksResourceNotFoundException::new);
        failureInternal(account, dataset, criteriaKey, category, remoteCode);
    }

    private void failureInternal(HksAccount account, String dataset, String criteriaKey, String category, String remoteCode) {
        HksReferenceSyncState state = state(account, dataset, criteriaKey);
        state.failure(Instant.now(), category, remoteCode);
        stateRepository.save(state);
        auditService.record(account.getOrganization().getId(), null, AuditEntityType.HKS_REFERENCE_SYNC, state.getId(),
                AuditAction.SYNC, Map.of("dataset", dataset, "syncStatus", state.getStatus(),
                        "failureCategory", category));
    }

    private HksReferenceSyncState state(HksAccount account, String dataset, String criteriaKey) {
        return stateRepository.findForUpdate(account.getOrganization().getId(), account.getId(), dataset, criteriaKey)
                .orElseGet(() -> stateRepository.saveAndFlush(new HksReferenceSyncState(
                        account.getOrganization(), account, dataset, criteriaKey)));
    }
    private String attributes(Map<String, String> values) {
        Base64.Encoder encoder = Base64.getUrlEncoder().withoutPadding();
        return new TreeMap<>(values).entrySet().stream()
                .map(entry -> entry.getKey() + "=" + encoder.encodeToString(
                        nullToEmpty(entry.getValue()).getBytes(StandardCharsets.UTF_8)))
                .reduce((left, right) -> left + ";" + right).orElse("");
    }
    private static String sha256(String value) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8))); }
        catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }
    private static String nullToEmpty(String value) { return value == null ? "" : value; }
}
