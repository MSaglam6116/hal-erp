package com.halerp.backend.hks.persistence;

import com.halerp.backend.hks.domain.HksReconciliationAttempt;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.*;

public interface HksReconciliationAttemptRepository extends JpaRepository<HksReconciliationAttempt, UUID> {
    List<HksReconciliationAttempt> findAllByNotificationIdAndOrganizationIdOrderByAttemptedAtAsc(UUID notificationId, UUID organizationId);
}
