package com.halerp.backend.hks.persistence;

import com.halerp.backend.hks.domain.HksLotAssociation;
import com.halerp.backend.hks.domain.HksLotAssociationStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface HksLotAssociationRepository extends JpaRepository<HksLotAssociation, UUID> {
    Optional<HksLotAssociation> findByIdAndOrganizationId(UUID id, UUID organizationId);

    List<HksLotAssociation> findAllByOrganizationIdAndKunyeIdOrderByCreatedAtDesc(UUID organizationId, UUID kunyeId);

    List<HksLotAssociation> findAllByOrganizationIdAndLotIdOrderByCreatedAtDesc(UUID organizationId, UUID lotId);

    boolean existsByOrganizationIdAndAccountIdAndKunyeIdAndLotIdAndStatus(
            UUID organizationId, UUID accountId, UUID kunyeId, UUID lotId, HksLotAssociationStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select association from HksLotAssociation association "
            + "where association.id=:id and association.organization.id=:organizationId")
    Optional<HksLotAssociation> findForUpdate(@Param("id") UUID id, @Param("organizationId") UUID organizationId);

    @Query("select coalesce(sum(association.associatedQuantity), 0) from HksLotAssociation association "
            + "where association.organization.id=:organizationId and association.lot.id=:lotId "
            + "and association.status = com.halerp.backend.hks.domain.HksLotAssociationStatus.ACTIVE "
            + "and (:excludeId is null or association.id <> :excludeId)")
    BigDecimal sumActiveQuantityForLot(@Param("organizationId") UUID organizationId, @Param("lotId") UUID lotId,
            @Param("excludeId") UUID excludeId);
}
