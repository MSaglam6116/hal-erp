package com.halerp.backend.subscription.persistence;

import com.halerp.backend.subscription.domain.*;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.util.*;

public interface SubscriptionOrderRepository extends JpaRepository<SubscriptionOrder, UUID> {
    long countByStatus(SubscriptionOrderStatus status);
    @EntityGraph(attributePaths = {"organization", "createdBy"})
    List<SubscriptionOrder> findAllByOrganizationIdOrderByCreatedAtDescIdDesc(UUID organizationId, Pageable pageable);

    @EntityGraph(attributePaths = {"organization", "createdBy"})
    Optional<SubscriptionOrder> findByIdAndOrganizationId(UUID id, UUID organizationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @EntityGraph(attributePaths = {"organization", "createdBy"})
    @Query("select subscriptionOrder from SubscriptionOrder subscriptionOrder where subscriptionOrder.id = :id")
    Optional<SubscriptionOrder> findByIdForUpdate(@Param("id") UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @EntityGraph(attributePaths = {"organization", "createdBy"})
    @Query("select subscriptionOrder from SubscriptionOrder subscriptionOrder where subscriptionOrder.id = :id and subscriptionOrder.organization.id = :organizationId")
    Optional<SubscriptionOrder> findByIdAndOrganizationIdForUpdate(@Param("id") UUID id,
                                                                   @Param("organizationId") UUID organizationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @EntityGraph(attributePaths = {"organization", "createdBy"})
    @Query("select subscriptionOrder from SubscriptionOrder subscriptionOrder where subscriptionOrder.organization.id = :organizationId and subscriptionOrder.status in (com.halerp.backend.subscription.domain.SubscriptionOrderStatus.AWAITING_PAYMENT, com.halerp.backend.subscription.domain.SubscriptionOrderStatus.PAYMENT_REPORTED)")
    Optional<SubscriptionOrder> findOpenForUpdate(@Param("organizationId") UUID organizationId);

    @EntityGraph(attributePaths = {"organization", "createdBy"})
    Page<SubscriptionOrder> findAllByStatusOrderBySubmittedAtAscIdAsc(SubscriptionOrderStatus status, Pageable pageable);

    @EntityGraph(attributePaths = {"organization", "createdBy"})
    Page<SubscriptionOrder> findAllByOrderByCreatedAtDescIdDesc(Pageable pageable);
}
