package com.halerp.backend.subscription.persistence;

import com.halerp.backend.subscription.domain.OrganizationSubscription;
import com.halerp.backend.subscription.domain.SubscriptionStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OrganizationSubscriptionRepository extends JpaRepository<OrganizationSubscription, UUID> {
    @EntityGraph(attributePaths = "organization")
    Optional<OrganizationSubscription> findByOrganizationId(UUID organizationId);

    boolean existsByOrganizationId(UUID organizationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @EntityGraph(attributePaths = "organization")
    @Query("select subscription from OrganizationSubscription subscription where subscription.organization.id = :organizationId")
    Optional<OrganizationSubscription> findByOrganizationIdForUpdate(@Param("organizationId") UUID organizationId);

    @EntityGraph(attributePaths = "organization")
    @Query("select subscription from OrganizationSubscription subscription order by subscription.organization.name, subscription.organization.id")
    List<OrganizationSubscription> findAllForPlatform();

    @Query("""
            select subscription.status as status, subscription.endsAt as endsAt
            from OrganizationSubscription subscription
            where subscription.organization.id = :organizationId
            """)
    Optional<SubscriptionAccessView> findAccessByOrganizationId(@Param("organizationId") UUID organizationId);

    interface SubscriptionAccessView {
        SubscriptionStatus getStatus();
        Instant getEndsAt();
    }
}
