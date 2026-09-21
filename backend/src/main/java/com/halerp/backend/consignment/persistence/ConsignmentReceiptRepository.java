package com.halerp.backend.consignment.persistence;

import com.halerp.backend.consignment.domain.ConsignmentReceipt;
import com.halerp.backend.consignment.domain.ConsignmentReceiptStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ConsignmentReceiptRepository extends JpaRepository<ConsignmentReceipt, UUID>,
        JpaSpecificationExecutor<ConsignmentReceipt> {
    Optional<ConsignmentReceipt> findByIdAndOrganizationId(UUID id, UUID organizationId);
    List<ConsignmentReceipt> findAllByBranchIdAndOrganizationIdOrderByReceiptDateDescCreatedAtDesc(
            UUID branchId, UUID organizationId);
    boolean existsByBranchIdAndStatus(UUID branchId, ConsignmentReceiptStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select receipt from ConsignmentReceipt receipt where receipt.id=:id and receipt.organization.id=:organizationId")
    Optional<ConsignmentReceipt> findByIdForUpdate(@Param("id") UUID id,
                                                   @Param("organizationId") UUID organizationId);
}
