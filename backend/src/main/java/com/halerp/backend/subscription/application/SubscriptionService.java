package com.halerp.backend.subscription.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.AuditAction;
import com.halerp.backend.audit.domain.AuditEntityType;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.organization.persistence.OrganizationRepository;
import com.halerp.backend.platform.domain.PlatformUser;
import com.halerp.backend.platform.persistence.PlatformUserRepository;
import com.halerp.backend.shared.security.CurrentUser;
import com.halerp.backend.subscription.api.dto.*;
import com.halerp.backend.subscription.domain.*;
import com.halerp.backend.subscription.persistence.OrganizationSubscriptionRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

    public SubscriptionService(OrganizationSubscriptionRepository subscriptions,
                               OrganizationRepository organizations, PlatformUserRepository platformUsers,
                               CurrentUser currentUser, AuditService auditService, Clock clock) {
        this.subscriptions = subscriptions;
        this.organizations = organizations;
        this.platformUsers = platformUsers;
        this.currentUser = currentUser;
        this.auditService = auditService;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public SubscriptionResponse current() {
        return response(require(currentUser.organizationId()), clock.instant());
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
        requirePlatformActor();
        if (subscriptions.existsByOrganizationId(organization.getId())) {
            throw new SubscriptionConflictException("Organization already has a subscription");
        }
        Instant now = clock.instant();
        validatePeriod(request.startsAt(), request.endsAt(), now);
        String planCode = normalizePlan(request.planCode());
        OrganizationSubscription subscription;
        try {
            subscription = subscriptions.saveAndFlush(new OrganizationSubscription(
                    organization, planCode, request.startsAt(), request.endsAt(), now));
        } catch (DataIntegrityViolationException exception) {
            throw new SubscriptionConflictException("Organization already has a subscription");
        }
        auditService.recordPlatform(organization.getId(), AuditEntityType.ORGANIZATION_SUBSCRIPTION,
                subscription.getId(), AuditAction.CREATE, Map.of(
                        "planCode", planCode,
                        "toStatus", SubscriptionAccessStatus.ACTIVE,
                        "toExpiresAt", request.endsAt().toString()));
        return response(subscription, now);
    }

    @Transactional
    public SubscriptionResponse extend(UUID organizationId, ExtendSubscriptionRequest request) {
        PlatformUser actor = requirePlatformActor();
        Instant now = clock.instant();
        OrganizationSubscription subscription = requireForUpdate(organizationId);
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
        SubscriptionAccessStatus previousStatus = subscription.accessStatusAt(now);
        transition(() -> subscription.suspend(actor, now));
        subscriptions.saveAndFlush(subscription);
        auditTransition(subscription, organizationId, AuditAction.DEACTIVATE, previousStatus,
                subscription.accessStatusAt(now));
        return response(subscription, now);
    }

    @Transactional
    public SubscriptionResponse reactivate(UUID organizationId) {
        PlatformUser actor = requirePlatformActor();
        Instant now = clock.instant();
        OrganizationSubscription subscription = requireForUpdate(organizationId);
        SubscriptionAccessStatus previousStatus = subscription.accessStatusAt(now);
        transition(() -> subscription.reactivate(actor, now));
        subscriptions.saveAndFlush(subscription);
        auditTransition(subscription, organizationId, AuditAction.ACTIVATE, previousStatus,
                subscription.accessStatusAt(now));
        return response(subscription, now);
    }

    @Transactional
    public SubscriptionResponse cancel(UUID organizationId) {
        PlatformUser actor = requirePlatformActor();
        Instant now = clock.instant();
        OrganizationSubscription subscription = requireForUpdate(organizationId);
        SubscriptionAccessStatus previousStatus = subscription.accessStatusAt(now);
        transition(() -> subscription.cancel(actor, now));
        subscriptions.saveAndFlush(subscription);
        auditTransition(subscription, organizationId, AuditAction.CANCEL, previousStatus,
                subscription.accessStatusAt(now));
        return response(subscription, now);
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

    private static String normalizePlan(String planCode) {
        String normalized = planCode.trim().toUpperCase(Locale.ROOT);
        if (normalized.isEmpty() || normalized.length() > 50) {
            throw new InvalidSubscriptionRequestException("Invalid subscription plan code");
        }
        return normalized;
    }

    private static SubscriptionResponse response(OrganizationSubscription subscription, Instant now) {
        SubscriptionAccessStatus status = subscription.accessStatusAt(now);
        Organization organization = subscription.getOrganization();
        return new SubscriptionResponse(subscription.getId(), organization.getId(), organization.getCode(),
                organization.getName(), subscription.getPlanCode(), subscription.getStatus(), status,
                subscription.getStartsAt(), subscription.getEndsAt(), subscription.getLastExtendedAt(),
                subscription.getSuspendedAt(), subscription.getCancelledAt(),
                status == SubscriptionAccessStatus.ACTIVE, blockedReason(status),
                subscription.getCreatedAt(), subscription.getUpdatedAt());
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
