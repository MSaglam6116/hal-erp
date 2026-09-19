package com.halerp.backend.onboarding.application;

import com.halerp.backend.shared.validation.InputRules;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.*;
import com.halerp.backend.onboarding.api.dto.*;
import com.halerp.backend.onboarding.domain.*;
import com.halerp.backend.onboarding.persistence.*;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.shared.security.CurrentUser;
import com.halerp.backend.user.domain.AppUser;
import jakarta.persistence.EntityManager;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDate;
import java.util.*;

@Service
public class ImportBatchService {
    private final ImportBatchRepository batches; private final ImportRowRepository rows;
    private final ImportRowValidator validator; private final CurrentUser current;
    private final EntityManager entityManager; private final AuditService audit;

    public ImportBatchService(ImportBatchRepository batches, ImportRowRepository rows,
                              ImportRowValidator validator, CurrentUser current,
                              EntityManager entityManager, AuditService audit) {
        this.batches = batches; this.rows = rows; this.validator = validator; this.current = current;
        this.entityManager = entityManager; this.audit = audit;
    }

    @Transactional
    public ImportBatchResponse upload(ImportType type, LocalDate adoptionDate, MultipartFile file) {
        if (type.requiresAdoptionDate() && adoptionDate == null) throw new OnboardingImportException("Adoption date zorunludur.");
        if (!type.requiresAdoptionDate() && adoptionDate != null) throw new OnboardingImportException("Bu içe aktarma türü adoption date kabul etmez.");
        String filename = safeFilename(file == null ? null : file.getOriginalFilename()); byte[] content;
        try { content = file == null ? null : file.getBytes(); }
        catch (IOException exception) { throw new OnboardingImportException("CSV okunamadı."); }
        var parsed = PilotCsvParser.parse(type, content); UUID organizationId = current.organizationId();
        Organization organization = entityManager.getReference(Organization.class, organizationId);
        AppUser actor = entityManager.getReference(AppUser.class, current.userId());
        ImportBatch batch = batches.saveAndFlush(new ImportBatch(organization, type, filename, adoptionDate, actor));
        List<Map<String,String>> normalizedRows=parsed.rows().stream().map(x->normalize(x.data())).toList();
        List<ImportRowValidator.Validation> validations=validator.validateAll(organizationId,type,normalizedRows);
        Set<String> seen = new HashSet<>(); List<ImportRow> staged = new ArrayList<>(); int valid = 0, invalid = 0;
        for (int index=0;index<parsed.rows().size();index++) {
            var parsedRow=parsed.rows().get(index);Map<String,String> normalized=normalizedRows.get(index);
            var validation = validations.get(index); String key = duplicateKey(type, normalized);
            if (key != null && !seen.add(key) && validation.result() != ImportRowResult.INVALID)
                validation = new ImportRowValidator.Validation(ImportRowResult.DUPLICATE, null, validation.matchedId(), "Aynı dosyada tekrarlanan iş anahtarı; açık karar gerekli.");
            if (validation.result() == ImportRowResult.VALID) valid++; else invalid++;
            staged.add(new ImportRow(batch, parsedRow.rowNumber(), normalized, validation.result(), validation.decision(), validation.matchedId(), validation.message()));
        }
        rows.saveAllAndFlush(staged); batch.validated(staged.size(), valid, invalid); batches.saveAndFlush(batch);
        audit.record(organizationId, null, AuditEntityType.IMPORT_BATCH, batch.getId(), AuditAction.VALIDATE,
                Map.of("batchId", batch.getId(), "importType", type, "totalRowCount", staged.size(), "validRowCount", valid, "invalidRowCount", invalid));
        return response(batch);
    }

    @Transactional(readOnly = true) public ImportBatchResponse get(UUID id) { return response(owned(id)); }
    @Transactional(readOnly = true) public ImportPageResponse<ImportBatchResponse> list(int number, int size) {
        Page<ImportBatch> result = batches.findAllByOrganizationIdOrderByCreatedAtDesc(current.organizationId(), pageable(number, size)); return page(result.map(ImportBatchService::response));
    }
    @Transactional(readOnly = true) public ImportPageResponse<ImportRowResponse> rows(UUID id, int number, int size) {
        owned(id); Page<ImportRow> result = rows.findAllByBatchIdOrderByRowNumberAsc(id, pageable(number, size)); return page(result.map(ImportBatchService::response));
    }
    @Transactional public ImportBatchResponse decide(UUID batchId, UUID rowId, ImportDecision decision) {
        ImportBatch batch = locked(batchId); ImportRow row = rows.findByIdAndBatchId(rowId, batchId).orElseThrow(() -> new OnboardingImportException("İçe aktarma satırı bulunamadı."));
        if (decision == ImportDecision.MATCH_EXISTING && row.getMatchedEntityId() == null) throw new OnboardingImportException("Eşleşen kayıt yok.");
        if (batch.getImportType().requiresAdoptionDate() && decision != ImportDecision.SKIP)
            throw new OnboardingImportException("Tekrarlanan açılış satırı yalnız atlanabilir; yeni bakiye veya stok için ayrı bir satır/batch kullanın.");
        if (decision == ImportDecision.CREATE_NEW) {
            if (batch.getImportType().requiresAdoptionDate()) throw new OnboardingImportException("Açılış satırı yeni ana kayıt oluşturamaz.");
            Map<String,String> d = row.getNormalizedData();
            if (batch.getImportType() == ImportType.PRODUCT || ImportRowValidator.empty(d.get("national_id")) != null || ImportRowValidator.empty(d.get("tax_number")) != null)
                throw new OnboardingImportException("Mevcut doğal anahtar için yeni kayıt oluşturulamaz.");
        }
        row.decide(decision, decision == ImportDecision.MATCH_EXISTING ? row.getMatchedEntityId() : null); rows.saveAndFlush(row); recount(batch); return response(batch);
    }
    @Transactional public ImportBatchResponse cancel(UUID id) {
        ImportBatch batch = locked(id); batch.cancel(); batches.saveAndFlush(batch);
        audit.record(current.organizationId(), null, AuditEntityType.IMPORT_BATCH, id, AuditAction.CANCEL, Map.of("batchId", id, "importType", batch.getImportType())); return response(batch);
    }

    private void recount(ImportBatch batch) {
        int valid = 0, invalid = 0;
        for (ImportRow row : rows.findAllByBatchIdOrderByRowNumberAsc(batch.getId())) {
            boolean resolved = row.getResult() == ImportRowResult.VALID || row.getResult() == ImportRowResult.SKIPPED
                    || (row.getResult() == ImportRowResult.MATCHED_EXISTING && row.getDecision() == ImportDecision.MATCH_EXISTING);
            if (resolved) valid++; else invalid++;
        }
        batch.recount(valid, invalid); batches.saveAndFlush(batch);
    }
    private ImportBatch owned(UUID id) { return batches.findByIdAndOrganizationId(id, current.organizationId()).orElseThrow(() -> new OnboardingImportException("İçe aktarma paketi bulunamadı.")); }
    private ImportBatch locked(UUID id) { return batches.findOwnedForUpdate(id, current.organizationId()).orElseThrow(() -> new OnboardingImportException("İçe aktarma paketi bulunamadı.")); }
    private static Pageable pageable(int number, int size) { return PageRequest.of(Math.max(0, number), Math.min(100, Math.max(1, size))); }
    private static <T> ImportPageResponse<T> page(Page<T> p) { return new ImportPageResponse<>(p.getContent(), p.getNumber(), p.getSize(), p.getTotalElements(), p.getTotalPages(), p.isFirst(), p.isLast()); }
    private static String safeFilename(String value) {
        if (value == null || value.isBlank() || value.indexOf('\0') >= 0) throw new OnboardingImportException("CSV dosya adı geçersiz.");
        String normalized = value.replace('\\', '/'); String name = normalized.substring(normalized.lastIndexOf('/') + 1).trim();
        if (name.isBlank() || name.length() > 255 || !name.toLowerCase(Locale.ROOT).endsWith(".csv")) throw new OnboardingImportException("Yalnız .csv dosyası desteklenir."); return name;
    }
    private static Map<String,String> normalize(Map<String,String> source) {
        Map<String,String> result = new LinkedHashMap<>(); source.forEach((key,value) -> {
            String normalized = value == null ? "" : value.trim();
            if (Set.of("code","product_code","branch_code","unit","type").contains(key)) normalized = normalized.toUpperCase(Locale.ROOT);
            if (key.equals("email")) normalized = normalized.toLowerCase(Locale.ROOT);
            if (key.equals("phone")) { String phone = InputRules.normalizePhone(normalized); if (phone != null) normalized = phone; } result.put(key, normalized);
        }); return result;
    }
    private static String duplicateKey(ImportType type, Map<String,String> d) {
        return switch (type) {
            case PRODUCT -> "P:" + d.get("code");
            case CUSTOMER, PRODUCER -> { String n = ImportRowValidator.empty(d.get("national_id")), t = ImportRowValidator.empty(d.get("tax_number")); yield n != null ? "N:" + n : t != null ? "T:" + t : "NAME:" + d.getOrDefault("name", "").toUpperCase(Locale.ROOT); }
            case CUSTOMER_OPENING_BALANCE, PRODUCER_OPENING_BALANCE -> { String n = ImportRowValidator.empty(d.get("national_id")); yield n != null ? "N:" + n : "T:" + d.get("tax_number"); }
            case OPENING_INVENTORY -> "I:" + d.get("branch_code") + ":" + d.get("product_code");
        };
    }
    public static ImportBatchResponse response(ImportBatch b) { return new ImportBatchResponse(b.getId(), b.getImportType(), b.getOriginalFilename(), b.getStatus(), b.getAdoptionDate(), b.getCreatedBy().getId(), b.getCreatedBy().getUsername(), b.getCreatedAt(), b.getValidatedAt(), b.getCompletedAt(), b.getTotalRowCount(), b.getValidRowCount(), b.getInvalidRowCount(), b.getImportedRowCount(), b.getSkippedRowCount(), b.getFailureMessage()); }
    private static ImportRowResponse response(ImportRow r) { return new ImportRowResponse(r.getId(), r.getRowNumber(), r.getNormalizedData(), r.getResult(), r.getDecision(), r.getMatchedEntityId(), r.getImportedEntityId(), r.getMessage(), r.getImportedAt()); }
}
