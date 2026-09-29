package com.halerp.backend.hks.persistence;

import com.halerp.backend.hks.domain.HksNotification;
import com.halerp.backend.hks.domain.HksNotificationSourceType;
import com.halerp.backend.hks.domain.HksNotificationStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.*;

public interface HksNotificationRepository extends JpaRepository<HksNotification, UUID> {
    Optional<HksNotification> findByIdAndOrganizationId(UUID id, UUID organizationId);
    Optional<HksNotification> findByOrganizationIdAndBusinessCommandKey(UUID organizationId, String key);
    List<HksNotification> findAllByOrganizationIdOrderByCreatedAtDesc(UUID organizationId);
    List<HksNotification> findAllByOrganizationIdAndStatusOrderByCreatedAtDesc(UUID organizationId, HksNotificationStatus status);

    /**
     * The one notification for this source that has not reached the CANCELLED_BEFORE_SEND dead end
     * - at most one such row can exist per {@code uk_hks_notification_sale_active} (V48), so this is
     * effectively "the live bildirim, if any" for a SALE_KUNYE_ALLOCATION source.
     */
    Optional<HksNotification> findByOrganizationIdAndSourceTypeAndSourceIdAndStatusNot(
            UUID organizationId, HksNotificationSourceType sourceType, UUID sourceId, HksNotificationStatus excludedStatus);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select notification from HksNotification notification where notification.id=:id and notification.organization.id=:organizationId")
    Optional<HksNotification> findForUpdate(@Param("id") UUID id, @Param("organizationId") UUID organizationId);

    @Query(value = """
            select n.* from hks_notifications n
             join hks_accounts a on a.id=n.account_id and a.organization_id=n.organization_id
             where n.status in ('READY','RETRY_WAIT')
               and a.enabled=true and a.account_mode='READ_WRITE'
               and (n.next_attempt_at is null or n.next_attempt_at <= :now)
               and n.source_type <> 'SALE_KUNYE_ALLOCATION'
               and not exists(select 1 from hks_notifications in_flight
                    where in_flight.account_id=n.account_id and in_flight.status='SENDING')
               and not exists (
                   select 1 from hks_notifications earlier
                    where earlier.account_id=n.account_id
                      and earlier.status in ('READY','RETRY_WAIT')
                      and (earlier.next_attempt_at is null or earlier.next_attempt_at <= :now)
                      and earlier.source_type <> 'SALE_KUNYE_ALLOCATION'
                      and (coalesce(earlier.next_attempt_at, earlier.created_at), earlier.created_at, earlier.id)
                          < (coalesce(n.next_attempt_at, n.created_at), n.created_at, n.id)
               )
             order by coalesce(n.next_attempt_at,n.created_at),n.created_at,n.id
             limit :limit for update of n skip locked
            """, nativeQuery = true)
    List<HksNotification> claimCandidates(@Param("now") Instant now, @Param("limit") int limit);

    @Query(value = """
            select n.* from hks_notifications n
             join hks_accounts a on a.id=n.account_id and a.organization_id=n.organization_id
             where n.status in ('READY','RETRY_WAIT')
               and a.enabled=true and a.account_mode='READ_WRITE'
               and (n.next_attempt_at is null or n.next_attempt_at <= :now)
               and (:saleDispatchEnabled = true or n.source_type <> 'SALE_KUNYE_ALLOCATION')
               and not exists(select 1 from hks_notifications in_flight
                    where in_flight.account_id=n.account_id and in_flight.status='SENDING')
               and not exists (
                   select 1 from hks_notifications earlier
                    where earlier.account_id=n.account_id
                      and earlier.status in ('READY','RETRY_WAIT')
                      and (earlier.next_attempt_at is null or earlier.next_attempt_at <= :now)
                      and (:saleDispatchEnabled = true or earlier.source_type <> 'SALE_KUNYE_ALLOCATION')
                      and (coalesce(earlier.next_attempt_at, earlier.created_at), earlier.created_at, earlier.id)
                          < (coalesce(n.next_attempt_at, n.created_at), n.created_at, n.id)
               )
             order by coalesce(n.next_attempt_at,n.created_at),n.created_at,n.id
             limit :limit for update of n skip locked
            """, nativeQuery = true)
    List<HksNotification> claimCandidatesForEnabledSources(@Param("now") Instant now,
            @Param("limit") int limit, @Param("saleDispatchEnabled") boolean saleDispatchEnabled);

    @Query(value = """
            select * from hks_notifications
             where status='SENDING' and lease_until < :now
             order by lease_until,id limit :limit for update skip locked
            """, nativeQuery = true)
    List<HksNotification> expiredClaims(@Param("now") Instant now, @Param("limit") int limit);
}
