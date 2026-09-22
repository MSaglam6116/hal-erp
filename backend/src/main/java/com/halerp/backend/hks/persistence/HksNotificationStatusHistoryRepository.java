package com.halerp.backend.hks.persistence;

import com.halerp.backend.hks.domain.HksNotificationStatusHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.*;

public interface HksNotificationStatusHistoryRepository extends JpaRepository<HksNotificationStatusHistory, UUID> {
    List<HksNotificationStatusHistory> findAllByNotificationIdAndOrganizationIdOrderByOccurredAtAsc(UUID notificationId, UUID organizationId);
}
