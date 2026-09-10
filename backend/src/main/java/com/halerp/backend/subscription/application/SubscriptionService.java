package com.halerp.backend.subscription.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.AuditAction;
import com.halerp.backend.audit.domain.AuditEntityType;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.organization.persistence.OrganizationRepository;
import com.halerp.backend.platform.domain.PlatformUser;
import com.halerp.backend.platform.application.PlatformCatalogService;
import com.halerp.backend.subscription.persistence.SubscriptionEventRepository;
import com.halerp.backend.platform.persistence.PlatformUserRepository;
import com.halerp.backend.shared.security.CurrentUser;
import com.halerp.backend.subscription.api.dto.*;
import com.halerp.backend.subscription.domain.*;
import com.halerp.backend.subscription.persistence.OrganizationSubscriptionRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.util.*;

@Service
public class SubscriptionService {
    private final OrganizationSubscriptionRepository subscriptions;
    private final OrganizationRepository organizations;
    private final PlatformUserRepository platformUsers;
    private final CurrentUser currentUser;
    private final AuditService auditService;
    private final Clock clock;
    private final PlatformCatalogService catalog;
    private final SubscriptionEventRepository events;

    public SubscriptionService(OrganizationSubscriptionRepository subscriptions,
                               OrganizationRepository organizations, PlatformUserRepository platformUsers,
                               CurrentUser currentUser, AuditService auditService, Clock clock,
                               PlatformCatalogService catalog, SubscriptionEventRepository events) {
        this.subscriptions = subscriptions;
        this.organizations = organizations;
        this.platformUsers = platformUsers;
        this.currentUser = currentUser;
        this.auditService = auditService;
        this.clock = clock;
        this.catalog = catalog;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public SubscriptionResponse current() {
        SubscriptionResponse response = response(require(currentUser.organizationId()), clock.instant());
        return currentUser.hasRole(com.halerp.backend.user.domain.UserRole.ORG_ADMIN)
                || currentUser.hasRole(com.halerp.backend.user.domain.UserRole.MANAGER)
                ? response : withoutCommercialTerms(response);
    }

    @Transactional(readOnly = true)
    public SubscriptionResponse findPlatform(UUID organizationId) {
        requirePlatformActor();
        return response(require(organizationId), clock.instant());
    }

    @Transactional(readOnly = true)
    public Optional<SubscriptionResponse> findOptionalPlatform(UUID organizationId) {
        requirePlatformActor();
        Instant now = clock.instant();
        return subscriptions.findByOrganizationId(organizationId).map(value -> response(value, now));
    }

    @Transactional(readOnly = true)
    public List<SubscriptionResponse> findAllPlatform() {
        requirePlatformActor();
        Instant now = clock.instant();
        return subscriptions.findAllForPlatform().stream().map(value -> response(value, now)).toList();
    }

    @Transactional
    public SubscriptionResponse create(UUID organizationId, CreateSubscriptionRequest request) {
        requirePlatformActor();
        Organization organization = organizations.findById(organizationId)
                .orElseThrow(() -> new com.halerp.backend.organization.application.OrganizationNotFoundException(organizationId));
        return createForOrganization(organization, request);
    }

    @Transactional
    public SubscriptionResponse createForOrganization(Organization organization, CreateSubscriptionRequest request) {
        PlatformUser actor = requirePlatformActor();
        if (subscriptions.existsByOrganizationId(organization.getId())) {
            throw new SubscriptionConflictException("Organization already has a subscription");
        }
        Instant now = clock.instant();
        var assignment = catalog.assign(request.productId());
        Instant endsAt = PlatformCatalogService.endAt(request.startsAt(), assignment.product().getDurationValue(),
                assignment.product().getDurationUnit());
        validatePeriod(request.startsAt(), endsAt, now);
        OrganizationSubscription subscription;
        try {
            subscription = subscriptions.saveAndFlush(new OrganizationSubscription(
                    organization, assignment.product(), assignment.price(), request.startsAt(), now));
        } catch (DataIntegrityViolationException exception) {
            throw new SubscriptionConflictException("Organization already has a subscription");
        }
        events.save(new SubscriptionEvent(subscription, "CREATED", actor.getId(), now, null));
        auditService.recordPlatform(organization.getId(), AuditEntityType.ORGANIZATION_SUBSCRIPTION,
                subscription.getId(), AuditAction.CREATE, Map.of(
                        "planCode", assignment.product().getSku(),
                        "toStatus", SubscriptionAccessStatus.ACTIVE,
                        "toExpiresAt", endsAt.toString()));
        return response(subscription, now);
    }

    @Transactional
    public SubscriptionResponse extend(UUID organizationId, ExtendSubscriptionRequest request) {
        PlatformUser actor = requirePlatformActor();
        Instant now = clock.instant();
        OrganizationSubscription subscription = requireForUpdate(organizationId);
        var previous = subscription.historyState();
        SubscriptionAccessStatus previousStatus = subscription.accessStatusAt(now);
        Instant previousEndsAt = subscription.getEndsAt();
        try {
            subscription.extend(request.endsAt(), actor, now);
        } catch (IllegalArgumentException exception) {
            throw new InvalidSubscriptionRequestException(exception.getMessage());
        } catch (IllegalStateException exception) {
            throw new SubscriptionConflictException(exception.getMessage());
        }
        subscriptions.saveAndFlush(subscription);
        events.save(new SubscriptionEvent(subscription, "EXTENDED", actor.getId(), now, previous));
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("fromStatus", previousStatus);
        metadata.put("toStatus", subscription.accessStatusAt(now));
        if (previousEndsAt != null) metadata.put("fromExpiresAt", previousEndsAt.toString());
        metadata.put("toExpiresAt", request.endsAt().toString());
        metadata.put("changedFields", List.of("endsAt"));
        auditService.recordPlatform(organizationId, AuditEntityType.ORGANIZATION_SUBSCRIPTION,
                subscription.getId(), AuditAction.UPDATE, metadata);
        return response(subscription, now);
    }

    @Transactional
    public SubscriptionResponse suspend(UUID organizationId) {
        PlatformUser actor = requirePlatformActor();
        Instant now = clock.instant();
        OrganizationSubscription subscription = requireForUpdate(organizationId);
        var previous = subscription.historyState();
        SubscriptionAccessStatus previousStatus = subscription.accessStatusAt(now);
        transition(() -> subscription.suspend(actor, now));
        subscriptions.saveAndFlush(subscription);
        events.save(new SubscriptionEvent(subscription, "SUSPENDED", actor.getId(), now, previous));
        auditTransition(subscription, organizationId, AuditAction.DEACTIVATE, previousStatus,
                subscription.accessStatusAt(now));
        return response(subscription, now);
    }

    @Transactional
    public SubscriptionResponse reactivate(UUID organizationId) {
        PlatformUser actor = requirePlatformActor();
        Instant now = clock.instant();
        OrganizationSubscription subscription = requireForUpdate(organizationId);
        var previous = subscription.historyState();
        SubscriptionAccessStatus previousStatus = subscription.accessStatusAt(now);
        transition(() -> subscription.reactivate(actor, now));
        subscriptions.saveAndFlush(subscription);
        events.save(new SubscriptionEvent(subscription, "REACTIVATED", actor.getId(), now, previous));
        auditTransition(subscription, organizationId, AuditAction.ACTIVATE, previousStatus,
                subscription.accessStatusAt(now));
        return response(subscription, now);
    }

    @Transactional
    public SubscriptionResponse cancel(UUID organizationId) {
        PlatformUser actor = requirePlatformActor();
        Instant now = clock.instant();
        OrganizationSubscription subscription = requireForUpdate(organizationId);
        var previous = subscription.historyState();
        SubscriptionAccessStatus previousStatus = subscription.accessStatusAt(now);
        transition(() -> subscription.cancel(actor, now));
        subscriptions.saveAndFlush(subscription);
        events.save(new SubscriptionEvent(subscription, "CANCELLED", actor.getId(), now, previous));
        auditTransition(subscription, organizationId, AuditAction.CANCEL, previousStatus,
                subscription.accessStatusAt(now));
        return response(subscription, now);
    }

    @Transactional
    public SubscriptionResponse changeProduct(UUID organizationId, ChangeSubscriptionProductRequest request) {
        PlatformUser actor = requirePlatformActor();
        var subscription = requireForUpdate(organizationId);
        var previous = subscription.historyState();
        Instant now = clock.instant();
        var assignment = catalog.assign(request.productId());
        transition(() -> subscription.changeProduct(assignment.product(), assignment.price(), now));
        subscriptions.saveAndFlush(subscription);
        events.save(new SubscriptionEvent(subscription, "PRODUCT_CHANGED", actor.getId(), now, previous));
        auditService.recordPlatform(organizationId, AuditEntityType.ORGANIZATION_SUBSCRIPTION, subscription.getId(),
                AuditAction.UPDATE, Map.of("type", "PRODUCT_CHANGED", "planCode", subscription.getProductSkuSnapshot()));
        return response(subscription, now);
    }

    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.MANDATORY)
    SubscriptionResponse approveOrder(SubscriptionOrder order, PlatformUser actor, Instant now) {
        OrganizationSubscription subscription = subscriptions.findByOrganizationIdForUpdate(order.getOrganization().getId())
                .orElse(null);
        Map<String, Object> previous = subscription == null ? null : subscription.historyState();
        if (subscription == null) {
            subscription = subscriptions.saveAndFlush(new OrganizationSubscription(order.getOrganization(), order, now));
        } else {
            subscription.applyApprovedOrder(order, actor, now);
            subscriptions.saveAndFlush(subscription);
        }
        events.save(new SubscriptionEvent(subscription, "ORDER_APPROVED", actor.getId(), now, previous, order.getId()));
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("referenceNumber", order.getOrderReference()); metadata.put("planCode", order.getProductSkuSnapshot());
        metadata.put("toStatus", subscription.accessStatusAt(now));
        if (subscription.getEndsAt() != null) metadata.put("toExpiresAt", subscription.getEndsAt().toString());
        auditService.recordPlatform(order.getOrganization().getId(), AuditEntityType.ORGANIZATION_SUBSCRIPTION,
                subscription.getId(), previous == null ? AuditAction.CREATE : AuditAction.UPDATE, metadata);
        return response(subscription, now);
    }

    @Transactional(readOnly = true)
    public List<SubscriptionEvent> history(UUID organizationId) {
        requirePlatformActor(); require(organizationId);
        return events.findAllByOrganizationIdOrderByOccurredAtDescIdDesc(organizationId);
    }

    private void auditTransition(OrganizationSubscription subscription, UUID organizationId,
                                 AuditAction action, SubscriptionAccessStatus previous,
                                 SubscriptionAccessStatus current) {
        auditService.recordPlatform(organizationId, AuditEntityType.ORGANIZATION_SUBSCRIPTION,
                subscription.getId(), action, Map.of("fromStatus", previous, "toStatus", current));
    }

    private PlatformUser requirePlatformActor() {
        if (!currentUser.isPlatformAdmin()) throw new AccessDeniedException("Access denied");
        return platformUsers.findById(currentUser.userId())
                .filter(PlatformUser::isActive)
                .orElseThrow(() -> new AccessDeniedException("Access denied"));
    }

    private OrganizationSubscription require(UUID organizationId) {
        return subscriptions.findByOrganizationId(organizationId)
                .orElseThrow(() -> new SubscriptionNotFoundException(organizationId));
    }

    private OrganizationSubscription requireForUpdate(UUID organizationId) {
        return subscriptions.findByOrganizationIdForUpdate(organizationId)
                .orElseThrow(() -> new SubscriptionNotFoundException(organizationId));
    }

    private static void transition(Runnable transition) {
        try {
            transition.run();
        } catch (IllegalStateException exception) {
            throw new SubscriptionConflictException(exception.getMessage());
        }
    }

    private static void validatePeriod(Instant startsAt, Instant endsAt, Instant now) {
        if (startsAt.isAfter(now)) {
            throw new InvalidSubscriptionRequestException("Subscription start must not be in the future");
        }
        if (!endsAt.isAfter(startsAt) || !endsAt.isAfter(now)) {
            throw new InvalidSubscriptionRequestException("Subscription expiration must be after its start and current time");
        }
    }

    public static SubscriptionResponse response(OrganizationSubscription subscription, Instant now) {
        SubscriptionAccessStatus status = subscription.accessStatusAt(now);
        Organization organization = subscription.getOrganization();
        return new SubscriptionResponse(subscription.getId(), organization.getId(), organization.getCode(),
                organization.getName(), subscription.getPlanCode(), subscription.getStatus(), status,
                subscription.getStartsAt(), subscription.getEndsAt(), subscription.getLastExtendedAt(),
                subscription.getSuspendedAt(), subscription.getCancelledAt(),
                status == SubscriptionAccessStatus.ACTIVE, blockedReason(status),
                subscription.getCreatedAt(), subscription.getUpdatedAt(),
                subscription.getProductId(), subscription.getProductSkuSnapshot(), subscription.getProductNameSnapshot(),
                subscription.getProductDurationValueSnapshot(), subscription.getProductDurationUnitSnapshot(),
                subscription.getProductDurationMonthsSnapshot(), subscription.getPriceId(), subscription.getAgreedNetAmount(),
                subscription.getAgreedVatRate(), agreedGrossAmount(subscription), subscription.getCurrency(),
                organization.isActive(), remainingDays(subscription, now), expirationState(subscription, now));
    }

    private static SubscriptionResponse withoutCommercialTerms(SubscriptionResponse value) {
        return new SubscriptionResponse(value.id(), value.organizationId(), value.organizationCode(),
                value.organizationName(), value.planCode(), value.configuredStatus(), value.status(),
                value.startsAt(), value.endsAt(), value.lastExtendedAt(), value.suspendedAt(), value.cancelledAt(),
                value.usable(), value.blockedReason(), value.createdAt(), value.updatedAt(), value.productId(),
                value.productSku(), value.productName(), value.durationValue(), value.durationUnit(),
                value.durationMonths(), null, null, null, null, null, value.organizationActive(),
                value.remainingDays(), value.expirationState());
    }

    public static BigDecimal agreedGrossAmount(OrganizationSubscription subscription) {
        if (subscription.getAgreedNetAmount() == null || subscription.getAgreedVatRate() == null) return null;
        return subscription.getAgreedNetAmount()
                .multiply(BigDecimal.ONE.add(subscription.getAgreedVatRate().movePointLeft(2)))
                .setScale(2, RoundingMode.HALF_UP);
    }

    public static Long remainingDays(OrganizationSubscription subscription, Instant now) {
        if (subscription.getEndsAt() == null) return null;
        long seconds = java.time.Duration.between(now, subscription.getEndsAt()).getSeconds();
        return seconds <= 0 ? 0 : (seconds + 86399) / 86400;
    }
    public static String expirationState(OrganizationSubscription subscription, Instant now) {
        var status = subscription.accessStatusAt(now);
        if (status != SubscriptionAccessStatus.ACTIVE) return status.name();
        Long days = remainingDays(subscription, now);
        return days == null || days > 30 ? "ACTIVE" : days <= 7 ? "CRITICAL" : "EXPIRING_SOON";
    }

    private static String blockedReason(SubscriptionAccessStatus status) {
        return switch (status) {
            case ACTIVE -> null;
            case SUSPENDED -> "Abonelik askıya alınmış.";
            case EXPIRED -> "Abonelik süresi dolmuş.";
            case CANCELLED -> "Abonelik iptal edilmiş.";
        };
    }
}
