package com.halerp.backend.subscription.persistence;

import com.halerp.backend.subscription.domain.SubscriptionEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;

public interface SubscriptionEventRepository extends JpaRepository<SubscriptionEvent, UUID> {
    List<SubscriptionEvent> findAllByOrganizationIdOrderByOccurredAtDescIdDesc(UUID organizationId);
}
