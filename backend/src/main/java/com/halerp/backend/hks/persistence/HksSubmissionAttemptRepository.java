package com.halerp.backend.hks.persistence;

import com.halerp.backend.hks.domain.HksSubmissionAttempt;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.util.*;

public interface HksSubmissionAttemptRepository extends JpaRepository<HksSubmissionAttempt, UUID> {
    List<HksSubmissionAttempt> findAllByNotificationIdAndOrganizationIdOrderByAttemptNumberAsc(UUID notificationId, UUID organizationId);
    Optional<HksSubmissionAttempt> findByNotificationIdAndAttemptNumber(UUID notificationId, int attemptNumber);
    Optional<HksSubmissionAttempt> findFirstByNotificationIdAndOrganizationIdOrderByAttemptNumberDesc(
            UUID notificationId, UUID organizationId);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select attempt from HksSubmissionAttempt attempt where attempt.notification.id=:notificationId and attempt.attemptNumber=:attemptNumber and attempt.organization.id=:organizationId")
    Optional<HksSubmissionAttempt> findForUpdate(@Param("notificationId") UUID notificationId,
                                                  @Param("attemptNumber") int attemptNumber,
                                                  @Param("organizationId") UUID organizationId);
}
