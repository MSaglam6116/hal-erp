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

    /**
     * Unlocked lookup used only to discover which association id(s) are candidates before they are
     * locked (see {@code HksKunyeAllocationService.allocatePhysicalBindings}); the caller must
     * re-fetch via {@link #findForUpdate} and re-check status before trusting associatedQuantity.
     */
    Optional<HksLotAssociation> findByOrganizationIdAndAccountIdAndKunyeIdAndLotIdAndStatus(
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

    /**
     * Sums ACTIVE coverage across every lot linked to a künye - one of the two ingredients (with
     * {@code HksKunye.initialQuantity}) used to derive Phase 5C's locally provable allocation
     * capacity, since a künye may be associated with more than one physical lot.
     */
    @Query("select coalesce(sum(association.associatedQuantity), 0) from HksLotAssociation association "
            + "where association.organization.id=:organizationId and association.kunye.id=:kunyeId "
            + "and association.status = com.halerp.backend.hks.domain.HksLotAssociationStatus.ACTIVE")
    BigDecimal sumActiveQuantityForKunye(@Param("organizationId") UUID organizationId, @Param("kunyeId") UUID kunyeId);
}
