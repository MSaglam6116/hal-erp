package com.halerp.backend.subscriptionorder;

import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.organization.persistence.OrganizationRepository;
import com.halerp.backend.platform.domain.PlatformPaymentSettings;
import com.halerp.backend.platform.domain.PlatformProduct;
import com.halerp.backend.platform.domain.PlatformProductPrice;
import com.halerp.backend.platform.domain.PlatformProductStatus;
import com.halerp.backend.platform.domain.PlatformUser;
import com.halerp.backend.platform.persistence.PlatformPaymentSettingsRepository;
import com.halerp.backend.platform.persistence.PlatformProductPriceRepository;
import com.halerp.backend.platform.persistence.PlatformProductRepository;
import com.halerp.backend.platform.persistence.PlatformUserRepository;
import com.halerp.backend.shared.security.AuthenticatedUserPrincipal;
import com.halerp.backend.subscription.api.dto.CreateSubscriptionOrderRequest;
import com.halerp.backend.subscription.api.dto.RejectSubscriptionOrderRequest;
import com.halerp.backend.subscription.api.dto.SubscriptionOrderResponse;
import com.halerp.backend.subscription.application.SubscriptionOrderException;
import com.halerp.backend.subscription.application.SubscriptionOrderService;
import com.halerp.backend.subscription.application.SubscriptionService;
import com.halerp.backend.subscription.domain.OrganizationSubscription;
import com.halerp.backend.subscription.domain.SubscriptionAccessStatus;
import com.halerp.backend.subscription.domain.SubscriptionDurationUnit;
import com.halerp.backend.subscription.domain.SubscriptionOrderStatus;
import com.halerp.backend.subscription.domain.SubscriptionPeriod;
import com.halerp.backend.subscription.domain.SubscriptionStatus;
import com.halerp.backend.subscription.persistence.OrganizationSubscriptionRepository;
import com.halerp.backend.subscription.persistence.SubscriptionEventRepository;
import com.halerp.backend.subscription.persistence.SubscriptionOrderRepository;
import com.halerp.backend.user.domain.AppUser;
import com.halerp.backend.user.domain.UserRole;
import com.halerp.backend.user.persistence.AppUserRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
@Import(SubscriptionOrderServicePostgresTests.FixedClockConfiguration.class)
class SubscriptionOrderServicePostgresTests {
    private static final Instant NOW = Instant.parse("2032-01-31T10:00:00Z");
    private static final LocalDate TODAY = LocalDate.of(2032, 1, 31);

    @Autowired SubscriptionOrderService orderService;
    @Autowired SubscriptionService subscriptionService;
    @Autowired SubscriptionOrderRepository orders;
    @Autowired OrganizationSubscriptionRepository subscriptions;
    @Autowired SubscriptionEventRepository events;
    @Autowired OrganizationRepository organizations;
    @Autowired AppUserRepository appUsers;
    @Autowired PlatformUserRepository platformUsers;
    @Autowired PlatformProductRepository products;
    @Autowired PlatformProductPriceRepository prices;
    @Autowired PlatformPaymentSettingsRepository paymentSettings;
    @Autowired JdbcTemplate jdbc;
    @Autowired EntityManager entityManager;

    @AfterEach
    void clearSecurity() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void orderUsesServerPriceDurationAndBankSnapshotsThatSurviveLaterChangesAndReferenceIsImmutable() {
        PlatformUser platform = platformActor();
        bank(platform, "Original", true);
        Tenant tenant = tenant("SNAPSHOT");
        ProductFixture offer = product(platform, "SNAPSHOT", "Original Package", 2,
                SubscriptionDurationUnit.MONTHS, true, PlatformProductStatus.ACTIVE,
                new BigDecimal("123.45"), new BigDecimal("20.00"), TODAY.minusDays(1));

        authenticateTenant(tenant);
        SubscriptionOrderResponse created = orderService.create(
                new CreateSubscriptionOrderRequest(offer.product().getId(), "  bank transfer note  "));
        SubscriptionOrderResponse repeated = orderService.create(
                new CreateSubscriptionOrderRequest(offer.product().getId(), "ignored on exact retry"));

        assertThat(repeated.id()).isEqualTo(created.id());
        assertThat(repeated.orderReference()).isEqualTo(created.orderReference());
        assertThat(created.orderReference()).matches("HAL-SIP-[0-9]{6,}");
        assertThat(created.status()).isEqualTo(SubscriptionOrderStatus.AWAITING_PAYMENT);
        assertThat(created.productId()).isEqualTo(offer.product().getId());
        assertThat(created.productSku()).isEqualTo(offer.product().getSku());
        assertThat(created.productName()).isEqualTo("Original Package");
        assertThat(created.durationValue()).isEqualTo(2);
        assertThat(created.durationUnit()).isEqualTo(SubscriptionDurationUnit.MONTHS);
        assertThat(created.priceId()).isEqualTo(offer.price().getId());
        assertThat(created.netAmount()).isEqualByComparingTo("123.45");
        assertThat(created.vatRate()).isEqualByComparingTo("20.00");
        assertThat(created.vatAmount()).isEqualByComparingTo("24.69");
        assertThat(created.grossAmount()).isEqualByComparingTo("148.14");
        assertThat(created.currency()).isEqualTo("TRY");
        assertThat(created.accountHolderName()).isEqualTo("Original Holder");
        assertThat(created.bankName()).isEqualTo("Original Bank");
        assertThat(created.iban()).isEqualTo("TR200000000000000000000001");
        assertThat(created.accountDetails()).isEqualTo("Original Branch");
        assertThat(created.instructionText()).isEqualTo("Original instruction");
        assertThat(created.tenantNote()).isEqualTo("bank transfer note");

        offer.product().update(offer.product().getSku(), "Renamed Package", null, null,
                2, SubscriptionDurationUnit.MONTHS, offer.product().getSortOrder(), true, platform.getId(), NOW.plusSeconds(10));
        products.saveAndFlush(offer.product());
        offer.price().closeAt(TODAY);
        prices.saveAndFlush(offer.price());
        prices.saveAndFlush(new PlatformProductPrice(offer.product().getId(), new BigDecimal("500.00"),
                new BigDecimal("10.00"), "TRY", TODAY, null, platform.getId(), NOW.plusSeconds(10)));
        bank(platform, "Changed", true);
        entityManager.clear();

        authenticateTenant(tenant);
        SubscriptionOrderResponse historical = orderService.tenantGet(created.id());
        assertThat(historical.productName()).isEqualTo("Original Package");
        assertThat(historical.durationValue()).isEqualTo(2);
        assertThat(historical.durationUnit()).isEqualTo(SubscriptionDurationUnit.MONTHS);
        assertThat(historical.netAmount()).isEqualByComparingTo("123.45");
        assertThat(historical.vatAmount()).isEqualByComparingTo("24.69");
        assertThat(historical.grossAmount()).isEqualByComparingTo("148.14");
        assertThat(historical.accountHolderName()).isEqualTo("Original Holder");
        assertThat(historical.bankName()).isEqualTo("Original Bank");
        assertThat(historical.iban()).isEqualTo("TR200000000000000000000001");
        assertThat(historical.instructionText()).isEqualTo("Original instruction");

        assertThatThrownBy(() -> jdbc.update("update subscription_orders set order_reference=? where id=?",
                "CLIENT-SUPPLIED", created.id()))
                .isInstanceOf(DataAccessException.class)
                .hasStackTraceContaining("Order reference is immutable");
    }

    @Test
    void hiddenInactiveAndUnpricedPackagesAreRejectedBeforeAnOrderIsOpened() {
        PlatformUser platform = platformActor();
        bank(platform, "Reject", true);
        Tenant tenant = tenant("REJECTION");
        ProductFixture hidden = product(platform, "HIDDEN", "Hidden", 30, SubscriptionDurationUnit.DAYS,
                false, PlatformProductStatus.ACTIVE, new BigDecimal("10.00"), new BigDecimal("20.00"), TODAY);
        ProductFixture inactive = product(platform, "INACTIVE", "Inactive", 1, SubscriptionDurationUnit.MONTHS,
                true, PlatformProductStatus.INACTIVE, new BigDecimal("20.00"), new BigDecimal("20.00"), TODAY);
        ProductFixture noPrice = product(platform, "NO-PRICE", "No price", 1, SubscriptionDurationUnit.MONTHS,
                true, PlatformProductStatus.ACTIVE, null, null, TODAY);
        authenticateTenant(tenant);

        assertConflict(() -> orderService.create(new CreateSubscriptionOrderRequest(hidden.product().getId(), null)));
        assertConflict(() -> orderService.create(new CreateSubscriptionOrderRequest(inactive.product().getId(), null)));
        assertConflict(() -> orderService.create(new CreateSubscriptionOrderRequest(noPrice.product().getId(), null)));
        assertThat(orderService.tenantHistory()).isEmpty();
    }

    @Test
    void paymentReportingIsIdempotentPendingListIsPlatformOnlyAndTenantBoundariesHold() {
        PlatformUser platform = platformActor();
        bank(platform, "Workflow", true);
        ProductFixture offer = product(platform, "WORKFLOW", "Workflow", 15, SubscriptionDurationUnit.DAYS,
                true, PlatformProductStatus.ACTIVE, new BigDecimal("75.00"), new BigDecimal("20.00"), TODAY);
        Tenant tenantA = tenant("TENANT-A");
        Tenant tenantB = tenant("TENANT-B");
        SubscriptionOrderResponse orderA = createOrder(tenantA, offer.product(), "A");
        SubscriptionOrderResponse orderB = createOrder(tenantB, offer.product(), "B");

        authenticateTenant(tenantA);
        SubscriptionOrderResponse reported = orderService.reportPayment(orderA.id(), TODAY,
                "  A Sender  ", "  paid  ", null);
        SubscriptionOrderResponse retry = orderService.reportPayment(orderA.id(), TODAY,
                "A Sender", "paid", null);
        assertThat(retry.id()).isEqualTo(reported.id());
        assertThat(retry.status()).isEqualTo(SubscriptionOrderStatus.PAYMENT_REPORTED);
        assertThat(retry.transferDate()).isEqualTo(TODAY);
        assertThat(retry.senderAccountName()).isEqualTo("A Sender");
        assertThat(retry.paymentNote()).isEqualTo("paid");
        assertThat(retry.submittedAt()).isEqualTo(NOW);
        assertConflict(() -> orderService.reportPayment(orderA.id(), TODAY, "A Sender", "changed", null));

        assertThat(orderService.tenantHistory()).extracting(SubscriptionOrderResponse::id).containsExactly(orderA.id());
        assertThatThrownBy(() -> orderService.tenantGet(orderB.id()))
                .isInstanceOfSatisfying(SubscriptionOrderException.class,
                        exception -> assertThat(exception.getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
        assertThatThrownBy(() -> orderService.reportPayment(orderB.id(), TODAY, "stolen", null, null))
                .isInstanceOfSatisfying(SubscriptionOrderException.class,
                        exception -> assertThat(exception.getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
        assertThatThrownBy(() -> orderService.approve(orderA.id())).isInstanceOf(AccessDeniedException.class);

        authenticateTenant(tenantB);
        assertThatThrownBy(() -> orderService.reportPayment(orderB.id(), TODAY.minusDays(1), "B Sender", null, null))
                .isInstanceOfSatisfying(SubscriptionOrderException.class,
                        exception -> assertThat(exception.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
        assertThatThrownBy(() -> orderService.reportPayment(orderB.id(), TODAY.plusDays(1), "B Sender", null, null))
                .isInstanceOfSatisfying(SubscriptionOrderException.class,
                        exception -> assertThat(exception.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
        MockMultipartFile invalidReceipt = new MockMultipartFile("receipt", "transfer.pdf", "application/pdf",
                "not a pdf".getBytes(StandardCharsets.UTF_8));
        assertThatThrownBy(() -> orderService.reportPayment(orderB.id(), TODAY, "B Sender", null, invalidReceipt))
                .isInstanceOfSatisfying(SubscriptionOrderException.class,
                        exception -> assertThat(exception.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
        assertThat(orderService.tenantGet(orderB.id()).status()).isEqualTo(SubscriptionOrderStatus.AWAITING_PAYMENT);

        Tenant tenantC = tenant("TENANT-C");
        SubscriptionOrderResponse orderC = createOrder(tenantC, offer.product(), "C");
        authenticateTenant(tenantC);
        MockMultipartFile validReceipt = new MockMultipartFile("receipt", "transfer.pdf", "application/pdf",
                "%PDF-1.7 receipt".getBytes(StandardCharsets.US_ASCII));
        SubscriptionOrderResponse reportedWithReceipt = orderService.reportPayment(orderC.id(), TODAY, "C Sender", null, validReceipt);
        SubscriptionOrderResponse retriedWithReceipt = orderService.reportPayment(orderC.id(), TODAY, "C Sender", null, validReceipt);
        assertThat(reportedWithReceipt.receiptAvailable()).isTrue();
        assertThat(retriedWithReceipt.id()).isEqualTo(reportedWithReceipt.id());

        authenticatePlatform(platform);
        var pending = orderService.platformList(SubscriptionOrderStatus.PAYMENT_REPORTED, 0, 100);
        assertThat(pending.content()).extracting(SubscriptionOrderResponse::id).contains(orderA.id(), orderC.id()).doesNotContain(orderB.id());
        assertThat(orderService.platformGet(orderB.id()).organizationId()).isEqualTo(tenantB.organization().getId());
        assertThat(orderService.platformReceipt(orderC.id()).resource().exists()).isTrue();
    }

    @Test
    void approveRejectAndDuplicateApprovalProduceOneApprovedSubscriptionHistoryEvent() {
        PlatformUser platform = platformActor();
        bank(platform, "Review", true);
        ProductFixture offer = product(platform, "REVIEW", "Review", 1, SubscriptionDurationUnit.MONTHS,
                true, PlatformProductStatus.ACTIVE, new BigDecimal("250.00"), new BigDecimal("20.00"), TODAY);
        Tenant approvedTenant = tenant("APPROVED");
        Tenant rejectedTenant = tenant("REJECTED");
        SubscriptionOrderResponse approvedOrder = createAndReport(approvedTenant, offer.product());
        SubscriptionOrderResponse rejectedOrder = createAndReport(rejectedTenant, offer.product());
        authenticatePlatform(platform);

        SubscriptionOrderResponse firstApproval = orderService.approve(approvedOrder.id());
        SubscriptionOrderResponse duplicateApproval = orderService.approve(approvedOrder.id());
        SubscriptionOrderResponse rejection = orderService.reject(rejectedOrder.id(),
                new RejectSubscriptionOrderRequest("  transfer could not be matched  "));

        assertThat(firstApproval.status()).isEqualTo(SubscriptionOrderStatus.APPROVED);
        assertThat(duplicateApproval.id()).isEqualTo(firstApproval.id());
        assertThat(rejection.status()).isEqualTo(SubscriptionOrderStatus.REJECTED);
        assertThat(rejection.rejectionReason()).isEqualTo("transfer could not be matched");
        assertConflict(() -> orderService.approve(rejectedOrder.id()));
        assertThat(orderService.reject(rejectedOrder.id(), new RejectSubscriptionOrderRequest("transfer could not be matched")).id())
                .isEqualTo(rejectedOrder.id());
        assertConflict(() -> orderService.reject(rejectedOrder.id(), new RejectSubscriptionOrderRequest("changed rejection")));
        assertConflict(() -> orderService.reject(approvedOrder.id(), new RejectSubscriptionOrderRequest("late rejection")));

        OrganizationSubscription subscription = subscriptions.findByOrganizationId(
                approvedTenant.organization().getId()).orElseThrow();
        assertThat(orders.findById(approvedOrder.id()).orElseThrow().getApprovedSubscriptionId())
                .isEqualTo(subscription.getId());
        var history = subscriptionService.history(approvedTenant.organization().getId());
        assertThat(history).filteredOn(event -> event.getEventType().equals("ORDER_APPROVED")).hasSize(1);
        assertThat(history.getFirst().getActorPlatformUserId()).isEqualTo(platform.getId());
        assertThat(history.getFirst().getOrderId()).isEqualTo(approvedOrder.id());
        assertThat(String.valueOf(history.getFirst().getCurrentState().get("productId")))
                .isEqualTo(offer.product().getId().toString());
        assertThat(events.findAllByOrganizationIdOrderByOccurredAtDescIdDesc(approvedTenant.organization().getId()))
                .filteredOn(event -> event.getEventType().equals("ORDER_APPROVED")).hasSize(1);
        authenticateTenant(approvedTenant);
        assertConflict(() -> orderService.reportPayment(approvedOrder.id(), TODAY, "duplicate", null, null));
    }

    @Test
    void activeRenewalStartsAfterTheRemainingTermInsteadOfDiscardingIt() {
        PlatformUser platform = platformActor();
        bank(platform, "Renewal", true);
        Tenant tenant = tenant("ACTIVE-RENEWAL");
        ProductFixture currentProduct = product(platform, "CURRENT", "Current", 10, SubscriptionDurationUnit.DAYS,
                true, PlatformProductStatus.ACTIVE, new BigDecimal("50.00"), new BigDecimal("20.00"), TODAY);
        ProductFixture renewalProduct = product(platform, "RENEW", "Renewal", 1, SubscriptionDurationUnit.MONTHS,
                true, PlatformProductStatus.ACTIVE, new BigDecimal("100.00"), new BigDecimal("20.00"), TODAY);
        OrganizationSubscription current = subscriptions.saveAndFlush(new OrganizationSubscription(
                tenant.organization(), currentProduct.product(), currentProduct.price(), NOW.minus(Duration.ofDays(2)), NOW.minus(Duration.ofDays(2))));
        Instant currentStart = current.getStartsAt();
        Instant remainingEnd = current.getEndsAt();
        SubscriptionOrderResponse order = createAndReport(tenant, renewalProduct.product());
        authenticatePlatform(platform);

        orderService.approve(order.id());

        OrganizationSubscription renewed = subscriptions.findByOrganizationId(tenant.organization().getId()).orElseThrow();
        assertThat(renewed.getStatus()).isEqualTo(SubscriptionStatus.ACTIVE);
        assertThat(renewed.getStartsAt()).isEqualTo(currentStart);
        assertThat(renewed.getEndsAt()).isEqualTo(SubscriptionPeriod.endAt(
                remainingEnd, 1, SubscriptionDurationUnit.MONTHS));
        assertThat(renewed.getProductId()).isEqualTo(renewalProduct.product().getId());
        assertThat(subscriptionService.findPlatform(tenant.organization().getId()).status())
                .isEqualTo(SubscriptionAccessStatus.ACTIVE);
        var approvedEvent = subscriptionService.history(tenant.organization().getId()).stream()
                .filter(event -> event.getEventType().equals("ORDER_APPROVED")).findFirst().orElseThrow();
        assertThat(approvedEvent.getPreviousState()).containsEntry("endsAt", remainingEnd.toString());
    }

    @Test
    void approvalsUseDaysAndCalendarMonthsAndHandleCancelledExpiredAndSuspendedSubscriptionsExplicitly() {
        PlatformUser platform = platformActor();
        bank(platform, "States", true);
        ProductFixture daily = product(platform, "DAILY", "Daily", 10, SubscriptionDurationUnit.DAYS,
                true, PlatformProductStatus.ACTIVE, new BigDecimal("10.00"), new BigDecimal("20.00"), TODAY);
        ProductFixture monthly = product(platform, "MONTHLY", "Monthly", 1, SubscriptionDurationUnit.MONTHS,
                true, PlatformProductStatus.ACTIVE, new BigDecimal("20.00"), new BigDecimal("20.00"), TODAY);

        Tenant dayTenant = tenant("FRESH-DAY");
        Tenant monthTenant = tenant("FRESH-MONTH");
        approve(dayTenant, daily.product(), platform);
        approve(monthTenant, monthly.product(), platform);
        assertThat(subscriptions.findByOrganizationId(dayTenant.organization().getId()).orElseThrow().getEndsAt())
                .isEqualTo(SubscriptionPeriod.endAt(NOW, 10, SubscriptionDurationUnit.DAYS));
        assertThat(subscriptions.findByOrganizationId(monthTenant.organization().getId()).orElseThrow().getEndsAt())
                .isEqualTo(SubscriptionPeriod.endAt(NOW, 1, SubscriptionDurationUnit.MONTHS));

        Tenant cancelledTenant = tenant("CANCELLED");
        OrganizationSubscription cancelled = new OrganizationSubscription(cancelledTenant.organization(), daily.product(),
                daily.price(), NOW.minus(Duration.ofDays(1)), NOW.minus(Duration.ofDays(1)));
        cancelled.cancel(platform, NOW.minusSeconds(60));
        subscriptions.saveAndFlush(cancelled);
        approve(cancelledTenant, daily.product(), platform);
        OrganizationSubscription restartedCancelled = subscriptions.findByOrganizationId(cancelledTenant.organization().getId()).orElseThrow();
        assertThat(restartedCancelled.getStatus()).isEqualTo(SubscriptionStatus.ACTIVE);
        assertThat(restartedCancelled.getStartsAt()).isEqualTo(NOW);
        assertThat(restartedCancelled.getEndsAt()).isEqualTo(SubscriptionPeriod.endAt(NOW, 10, SubscriptionDurationUnit.DAYS));

        Tenant expiredTenant = tenant("EXPIRED");
        subscriptions.saveAndFlush(new OrganizationSubscription(expiredTenant.organization(), daily.product(), daily.price(),
                NOW.minus(Duration.ofDays(20)), NOW.minus(Duration.ofDays(20))));
        approve(expiredTenant, monthly.product(), platform);
        OrganizationSubscription restartedExpired = subscriptions.findByOrganizationId(expiredTenant.organization().getId()).orElseThrow();
        assertThat(restartedExpired.getStatus()).isEqualTo(SubscriptionStatus.ACTIVE);
        assertThat(restartedExpired.getStartsAt()).isEqualTo(NOW);
        assertThat(restartedExpired.getEndsAt()).isEqualTo(SubscriptionPeriod.endAt(NOW, 1, SubscriptionDurationUnit.MONTHS));

        Tenant suspendedTenant = tenant("SUSPENDED");
        OrganizationSubscription suspended = new OrganizationSubscription(suspendedTenant.organization(), daily.product(),
                daily.price(), NOW.minus(Duration.ofDays(2)), NOW.minus(Duration.ofDays(2)));
        Instant suspendedStart = suspended.getStartsAt();
        Instant suspendedEnd = suspended.getEndsAt();
        suspended.suspend(platform, NOW.minus(Duration.ofDays(1)));
        subscriptions.saveAndFlush(suspended);
        approve(suspendedTenant, daily.product(), platform);
        OrganizationSubscription extendedSuspended = subscriptions.findByOrganizationId(suspendedTenant.organization().getId()).orElseThrow();
        assertThat(extendedSuspended.getStatus()).isEqualTo(SubscriptionStatus.SUSPENDED);
        assertThat(extendedSuspended.getStartsAt()).isEqualTo(suspendedStart);
        assertThat(extendedSuspended.getEndsAt()).isEqualTo(SubscriptionPeriod.endAt(
                suspendedEnd, 10, SubscriptionDurationUnit.DAYS));
        assertThat(subscriptionService.findPlatform(suspendedTenant.organization().getId()).status())
                .isEqualTo(SubscriptionAccessStatus.SUSPENDED);

        Tenant perpetualTenant = tenant("PERPETUAL");
        OrganizationSubscription perpetual = new OrganizationSubscription(perpetualTenant.organization(), daily.product(),
                daily.price(), NOW.minus(Duration.ofDays(2)), NOW.minus(Duration.ofDays(2)));
        ReflectionTestUtils.setField(perpetual, "endsAt", null);
        subscriptions.saveAndFlush(perpetual);
        authenticateTenant(perpetualTenant);
        assertConflict(() -> orderService.create(new CreateSubscriptionOrderRequest(monthly.product().getId(), null)));
        assertThat(subscriptions.findByOrganizationId(perpetualTenant.organization().getId()).orElseThrow().getEndsAt()).isNull();

        Tenant suspendedPerpetualTenant = tenant("SUSPENDED-PERPETUAL");
        OrganizationSubscription suspendedPerpetual = new OrganizationSubscription(suspendedPerpetualTenant.organization(),
                daily.product(), daily.price(), NOW.minus(Duration.ofDays(2)), NOW.minus(Duration.ofDays(2)));
        ReflectionTestUtils.setField(suspendedPerpetual, "endsAt", null);
        suspendedPerpetual.suspend(platform, NOW.minus(Duration.ofDays(1)));
        subscriptions.saveAndFlush(suspendedPerpetual);
        authenticateTenant(suspendedPerpetualTenant);
        assertConflict(() -> orderService.create(new CreateSubscriptionOrderRequest(monthly.product().getId(), null)));
        assertThat(subscriptions.findByOrganizationId(suspendedPerpetualTenant.organization().getId()).orElseThrow().getStatus())
                .isEqualTo(SubscriptionStatus.SUSPENDED);
    }

    private void approve(Tenant tenant, PlatformProduct product, PlatformUser platform) {
        SubscriptionOrderResponse order = createAndReport(tenant, product);
        authenticatePlatform(platform);
        orderService.approve(order.id());
    }

    private SubscriptionOrderResponse createAndReport(Tenant tenant, PlatformProduct product) {
        SubscriptionOrderResponse order = createOrder(tenant, product, null);
        authenticateTenant(tenant);
        return orderService.reportPayment(order.id(), TODAY, tenant.user().getUsername(), null, null);
    }

    private SubscriptionOrderResponse createOrder(Tenant tenant, PlatformProduct product, String note) {
        authenticateTenant(tenant);
        return orderService.create(new CreateSubscriptionOrderRequest(product.getId(), note));
    }

    private PlatformUser platformActor() {
        return platformUsers.saveAndFlush(new PlatformUser(unique("ORDER-PLATFORM"), null,
                "test-password-hash", "Order", "Reviewer"));
    }

    private Tenant tenant(String label) {
        Organization organization = organizations.saveAndFlush(new Organization(label, unique(label)));
        AppUser user = appUsers.saveAndFlush(new AppUser(organization, unique("ADMIN"), null,
                "test-password-hash", label, "Admin", Set.of(UserRole.ORG_ADMIN)));
        return new Tenant(organization, user);
    }

    private ProductFixture product(PlatformUser actor, String label, String name, int durationValue,
                                   SubscriptionDurationUnit durationUnit, boolean visible, PlatformProductStatus status,
                                   BigDecimal netAmount, BigDecimal vatRate, LocalDate validFrom) {
        PlatformProduct product = products.saveAndFlush(new PlatformProduct(unique(label), name, null, null,
                durationValue, durationUnit, 10, visible, actor.getId(), NOW));
        PlatformProductPrice price = null;
        if (netAmount != null) {
            price = prices.saveAndFlush(new PlatformProductPrice(product.getId(), netAmount, vatRate,
                    "TRY", validFrom, null, actor.getId(), NOW));
        }
        if (status == PlatformProductStatus.ACTIVE) {
            product.changeStatus(PlatformProductStatus.ACTIVE, actor.getId(), NOW);
        } else if (status == PlatformProductStatus.INACTIVE) {
            product.changeStatus(PlatformProductStatus.ACTIVE, actor.getId(), NOW);
            product.changeStatus(PlatformProductStatus.INACTIVE, actor.getId(), NOW);
        } else if (status == PlatformProductStatus.ARCHIVED) {
            product.changeStatus(PlatformProductStatus.ARCHIVED, actor.getId(), NOW);
        }
        if (status != PlatformProductStatus.DRAFT) products.saveAndFlush(product);
        return new ProductFixture(product, price);
    }

    private PlatformPaymentSettings bank(PlatformUser actor, String label, boolean active) {
        PlatformPaymentSettings value = paymentSettings.findBySettingKey(PlatformPaymentSettings.KEY).orElse(null);
        if (value == null) {
            value = new PlatformPaymentSettings(label + " Holder", label + " Bank",
                    iban(label), label + " Branch", label + " instruction", active, actor.getId(), NOW);
        } else {
            value.update(label + " Holder", label + " Bank", iban(label), label + " Branch",
                    label + " instruction", active, actor.getId(), NOW);
        }
        return paymentSettings.saveAndFlush(value);
    }

    private static String iban(String label) {
        return switch (label) {
            case "Original" -> "TR200000000000000000000001";
            case "Changed" -> "TR900000000000000000000002";
            default -> "TR630000000000000000000003";
        };
    }

    private static void authenticateTenant(Tenant tenant) {
        var principal = new AuthenticatedUserPrincipal(tenant.user().getId(), tenant.organization().getId(),
                tenant.user().getUsername(), Set.of(UserRole.ORG_ADMIN));
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                principal, null, List.of(new SimpleGrantedAuthority("ROLE_ORG_ADMIN"))));
    }

    private static void authenticatePlatform(PlatformUser actor) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                AuthenticatedUserPrincipal.platform(actor.getId(), actor.getUsername()), null,
                List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN"))));
    }

    private static void assertConflict(Runnable operation) {
        assertThatThrownBy(operation::run).isInstanceOfSatisfying(SubscriptionOrderException.class,
                exception -> assertThat(exception.getStatus()).isEqualTo(HttpStatus.CONFLICT));
    }

    private static String unique(String prefix) {
        String boundedPrefix = prefix.substring(0, Math.min(prefix.length(), 12));
        return (boundedPrefix + "-" + UUID.randomUUID()).toUpperCase(Locale.ROOT);
    }

    private record Tenant(Organization organization, AppUser user) {}
    private record ProductFixture(PlatformProduct product, PlatformProductPrice price) {}

    @TestConfiguration(proxyBeanMethods = false)
    static class FixedClockConfiguration {
        @Bean
        @Primary
        Clock subscriptionOrderTestClock() {
            return Clock.fixed(NOW, ZoneOffset.UTC);
        }
    }
}
