package com.halerp.backend.subscription.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.Instant;
import java.util.*;

@Entity
@Table(name = "subscription_events")
public class SubscriptionEvent {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @Column(name = "organization_id", nullable = false, updatable = false) private UUID organizationId;
    @Column(name = "subscription_id", nullable = false, updatable = false) private UUID subscriptionId;
    @Column(name = "event_type", nullable = false, length = 30, updatable = false) private String eventType;
    @Column(name = "actor_platform_user_id", updatable = false) private UUID actorPlatformUserId;
    @Column(name = "occurred_at", nullable = false, updatable = false) private Instant occurredAt;
    @Column(name = "product_id", nullable = false, updatable = false) private UUID productId;
    @Column(name = "order_id", updatable = false) private UUID orderId;
    @JdbcTypeCode(SqlTypes.JSON) @Column(name = "previous_state", columnDefinition = "jsonb", updatable = false) private Map<String, Object> previousState;
    @JdbcTypeCode(SqlTypes.JSON) @Column(name = "current_state", columnDefinition = "jsonb", nullable = false, updatable = false) private Map<String, Object> currentState;
    protected SubscriptionEvent() {}
    public SubscriptionEvent(OrganizationSubscription subscription, String type, UUID actor, Instant now, Map<String, Object> previous) {
        this(subscription, type, actor, now, previous, null);
    }
    public SubscriptionEvent(OrganizationSubscription subscription, String type, UUID actor, Instant now,
                             Map<String, Object> previous, UUID orderId) {
        organizationId = subscription.getOrganization().getId(); subscriptionId = subscription.getId();
        productId = subscription.getProductId(); eventType = type; actorPlatformUserId = actor; occurredAt = now;
        previousState = previous == null ? null : new LinkedHashMap<>(previous); currentState = subscription.historyState();
        this.orderId = orderId;
    }
    public UUID getId() { return id; }
    public UUID getOrganizationId() { return organizationId; }
    public UUID getSubscriptionId() { return subscriptionId; }
    public String getEventType() { return eventType; }
    public UUID getActorPlatformUserId() { return actorPlatformUserId; }
    public UUID getOrderId() { return orderId; }
    public Instant getOccurredAt() { return occurredAt; }
    public Map<String, Object> getPreviousState() { return previousState; }
    public Map<String, Object> getCurrentState() { return currentState; }
}
