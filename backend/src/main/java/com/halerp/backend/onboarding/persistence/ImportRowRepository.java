package com.halerp.backend.onboarding.persistence;

import com.halerp.backend.onboarding.domain.*;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ImportRowRepository extends JpaRepository<ImportRow, UUID> {
    Page<ImportRow> findAllByBatchIdOrderByRowNumberAsc(UUID batchId, Pageable pageable);
    List<ImportRow> findAllByBatchIdOrderByRowNumberAsc(UUID batchId);
    List<ImportRow> findTop100ByBatchIdAndImportedAtIsNullAndResultInOrderByRowNumberAsc(
            UUID batchId, Collection<ImportRowResult> results);
    long countByBatchIdAndResultIn(UUID batchId, Collection<ImportRowResult> results);
    long countByBatchIdAndResult(UUID batchId, ImportRowResult result);
    boolean existsByBatchIdAndRowNumber(UUID batchId, int rowNumber);
    Optional<ImportRow> findByIdAndBatchId(UUID id, UUID batchId);
}
