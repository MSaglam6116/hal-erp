package com.halerp.backend.onboarding.persistence;

import com.halerp.backend.onboarding.domain.OpeningInventoryRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface OpeningInventoryRecordRepository extends JpaRepository<OpeningInventoryRecord, UUID> {
    Optional<OpeningInventoryRecord> findByImportRowId(UUID importRowId);
    @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select opening from OpeningInventoryRecord opening where opening.id=:id")
    Optional<OpeningInventoryRecord> findByIdForUpdate(@Param("id") UUID id);
}
