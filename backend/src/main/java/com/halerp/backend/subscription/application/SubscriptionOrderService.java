package com.halerp.backend.subscription.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.*;
import com.halerp.backend.organization.persistence.OrganizationRepository;
import com.halerp.backend.platform.application.*;
import com.halerp.backend.platform.domain.*;
import com.halerp.backend.platform.persistence.*;
import com.halerp.backend.shared.api.PageResponse;
import com.halerp.backend.shared.security.CurrentUser;
import com.halerp.backend.subscription.api.dto.*;
import com.halerp.backend.subscription.domain.*;
import com.halerp.backend.subscription.persistence.*;
import com.halerp.backend.user.domain.*;
import jakarta.persistence.EntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.*;
import java.util.*;

@Service
public class SubscriptionOrderService {
    private final SubscriptionOrderRepository orders;
    private final PlatformProductRepository products;
    private final EffectivePlatformPriceService effectivePrices;
    private final PlatformPaymentSettingsService paymentSettings;
    private final OrganizationRepository organizations;
    private final PlatformUserRepository platformUsers;
    private final SubscriptionService subscriptions;
    private final OrganizationSubscriptionRepository organizationSubscriptions;
    private final SubscriptionReceiptStorage receiptStorage;
    private final CurrentUser currentUser;
    private final AuditService audit;
    private final EntityManager entityManager;
    private final Clock clock;

    public SubscriptionOrderService(SubscriptionOrderRepository orders, PlatformProductRepository products,
                                    EffectivePlatformPriceService effectivePrices,
                                    PlatformPaymentSettingsService paymentSettings, OrganizationRepository organizations,
                                    PlatformUserRepository platformUsers, SubscriptionService subscriptions,
                                    OrganizationSubscriptionRepository organizationSubscriptions,
                                    SubscriptionReceiptStorage receiptStorage, CurrentUser currentUser,
                                    AuditService audit, EntityManager entityManager, Clock clock) {
        this.orders = orders; this.products = products; this.effectivePrices = effectivePrices;
        this.paymentSettings = paymentSettings; this.organizations = organizations; this.platformUsers = platformUsers;
        this.subscriptions = subscriptions; this.organizationSubscriptions = organizationSubscriptions;
        this.receiptStorage = receiptStorage; this.currentUser = currentUser;
        this.audit = audit; this.entityManager = entityManager; this.clock = clock;
    }

    @Transactional
    public SubscriptionOrderResponse create(CreateSubscriptionOrderRequest request) {
        requireTenantCommercialRole();
        UUID organizationId = currentUser.organizationId();
        var organization = organizations.findByIdForUpdate(organizationId)
                .orElseThrow(() -> missing("Organizasyon bulunamadı."));
        var open = orders.findOpenForUpdate(organizationId);
        if (open.isPresent()) {
            if (open.get().getProductId().equals(request.productId())) return SubscriptionOrderResponse.from(open.get());
            throw conflict("Organizasyonun sonuçlanmamış başka bir abonelik siparişi var.");
        }
        organizationSubscriptions.findByOrganizationIdForUpdate(organizationId).ifPresent(subscription -> {
            if (subscription.getEndsAt() == null && (subscription.getStatus() == SubscriptionStatus.ACTIVE
                    || subscription.getStatus() == SubscriptionStatus.SUSPENDED)) {
                throw conflict("Süresiz abonelik için self-servis yenileme talebi oluşturulamaz.");
            }
        });
        PlatformProduct product = products.findForUpdate(request.productId())
                .orElseThrow(() -> missing("Paket bulunamadı."));
        if (product.getStatus() != PlatformProductStatus.ACTIVE || !product.isVisible()
                || product.getDurationValue() == null || product.getDurationUnit() == null) {
            throw conflict("Bu paket abonelik talebine açık değil.");
        }
        PlatformProductPrice price = effectivePrices.current(List.of(product.getId())).get(product.getId());
        if (price == null) throw conflict("Paketin bugün için geçerli fiyatı bulunmuyor.");
        PlatformPaymentSettings settings = paymentSettings.requireActive();
        var actor = entityManager.getReference(AppUser.class, currentUser.userId());
        var order = new SubscriptionOrder(organization, actor, product, price, settings, request.tenantNote(), clock.instant());
        try { orders.saveAndFlush(order); }
        catch (DataIntegrityViolationException exception) { throw conflict("Abonelik siparişi oluşturulamadı."); }
        product.markSold(clock.instant());
        products.saveAndFlush(product);
        audit.record(organizationId, null, AuditEntityType.SUBSCRIPTION_ORDER, order.getId(), AuditAction.CREATE,
                Map.of("referenceNumber", order.getOrderReference(), "planCode", order.getProductSkuSnapshot()));
        return SubscriptionOrderResponse.from(order);
    }

    @Transactional(readOnly = true)
    public List<SubscriptionOrderResponse> tenantHistory() {
        requireTenantCommercialRole();
        return orders.findAllByOrganizationIdOrderByCreatedAtDescIdDesc(currentUser.organizationId(), PageRequest.of(0, 100))
                .stream().map(SubscriptionOrderResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public SubscriptionOrderResponse tenantGet(UUID id) {
        requireTenantCommercialRole();
        return SubscriptionOrderResponse.from(orders.findByIdAndOrganizationId(id, currentUser.organizationId())
                .orElseThrow(() -> missing("Sipariş bulunamadı.")));
    }

    @Transactional
    public SubscriptionOrderResponse reportPayment(UUID id, LocalDate transferDate, String senderAccountName,
                                                   String paymentNote, MultipartFile receipt) {
        requireTenantCommercialRole();
        SubscriptionOrder order = tenantOrderForUpdate(id);
        if (order.getStatus() == SubscriptionOrderStatus.PAYMENT_REPORTED) {
            boolean sameReceipt = receipt == null || receipt.isEmpty()
                    ? true
                    : Objects.equals(order.getReceiptSha256(), receiptStorage.digest(receipt));
            if (sameReceipt && order.samePaymentReport(transferDate, senderAccountName, paymentNote)) {
                return SubscriptionOrderResponse.from(order);
            }
            throw conflict("Ödeme bu sipariş için daha önce bildirildi.");
        }
        if (order.getStatus() != SubscriptionOrderStatus.AWAITING_PAYMENT) throw conflict("Bu sipariş ödeme bildirimine açık değil.");
        LocalDate orderDate = LocalDate.ofInstant(order.getCreatedAt(), PlatformCatalogService.BUSINESS_ZONE);
        if (transferDate == null || transferDate.isBefore(orderDate) || transferDate.isAfter(effectivePrices.today())) {
            throw invalid("Ödeme tarihi geçersiz.");
        }
        if (senderAccountName != null && senderAccountName.trim().length() > 150
                || paymentNote != null && paymentNote.trim().length() > 1000) throw invalid("Ödeme bildirimi alanları geçersiz.");
        SubscriptionReceiptStorage.StoredReceipt stored = null;
        if (receipt != null && !receipt.isEmpty()) stored = receiptStorage.store(order.getId(), receipt);
        try {
            SubscriptionOrder.Receipt metadata = stored == null ? null : new SubscriptionOrder.Receipt(
                    stored.storageKey(), stored.originalName(), stored.contentType(), stored.size(), stored.sha256());
            order.reportPayment(transferDate, senderAccountName, paymentNote, metadata, clock.instant());
            orders.saveAndFlush(order);
            rollbackDelete(order.getId(), stored);
            audit.record(currentUser.organizationId(), null, AuditEntityType.SUBSCRIPTION_ORDER, order.getId(), AuditAction.UPDATE,
                    Map.of("referenceNumber", order.getOrderReference(), "toStatus", order.getStatus()));
            return SubscriptionOrderResponse.from(order);
        } catch (RuntimeException exception) {
            if (stored != null) receiptStorage.delete(order.getId(), stored.storageKey());
            throw exception;
        }
    }

    @Transactional
    public SubscriptionOrderResponse cancelTenant(UUID id) {
        requireTenantCommercialRole();
        SubscriptionOrder order = tenantOrderForUpdate(id);
        if (order.getStatus() == SubscriptionOrderStatus.CANCELLED) return SubscriptionOrderResponse.from(order);
        transition(() -> order.cancel(clock.instant()));
        orders.saveAndFlush(order);
        audit.record(currentUser.organizationId(), null, AuditEntityType.SUBSCRIPTION_ORDER, order.getId(), AuditAction.CANCEL,
                Map.of("referenceNumber", order.getOrderReference(), "toStatus", order.getStatus()));
        return SubscriptionOrderResponse.from(order);
    }

    @Transactional(readOnly = true)
    public PageResponse<SubscriptionOrderResponse> platformList(SubscriptionOrderStatus status, int page, int size) {
        platformActor();
        var pageable = PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)));
        var rows = status == null ? orders.findAllByOrderByCreatedAtDescIdDesc(pageable)
                : orders.findAllByStatusOrderBySubmittedAtAscIdAsc(status, pageable);
        return PageResponse.from(rows.map(SubscriptionOrderResponse::from));
    }

    @Transactional(readOnly = true)
    public SubscriptionOrderResponse platformGet(UUID id) {
        platformActor();
        return SubscriptionOrderResponse.from(orders.findById(id).orElseThrow(() -> missing("Sipariş bulunamadı.")));
    }

    @Transactional
    public SubscriptionOrderResponse approve(UUID id) {
        PlatformUser actor = platformActor();
        SubscriptionOrder order = orders.findByIdForUpdate(id).orElseThrow(() -> missing("Sipariş bulunamadı."));
        if (order.getStatus() == SubscriptionOrderStatus.APPROVED) return SubscriptionOrderResponse.from(order);
        if (order.getStatus() != SubscriptionOrderStatus.PAYMENT_REPORTED) throw conflict("Yalnız ödeme bildirilen sipariş onaylanabilir.");
        var subscription = subscriptions.approveOrder(order, actor, clock.instant());
        transition(() -> order.approve(actor.getId(), subscription.id(), clock.instant()));
        orders.saveAndFlush(order);
        audit.recordPlatform(order.getOrganization().getId(), AuditEntityType.SUBSCRIPTION_ORDER, order.getId(), AuditAction.ACTIVATE,
                Map.of("referenceNumber", order.getOrderReference(), "toStatus", order.getStatus()));
        return SubscriptionOrderResponse.from(order);
    }

    @Transactional
    public SubscriptionOrderResponse reject(UUID id, RejectSubscriptionOrderRequest request) {
        PlatformUser actor = platformActor();
        SubscriptionOrder order = orders.findByIdForUpdate(id).orElseThrow(() -> missing("Sipariş bulunamadı."));
        String reason = request.reason().trim();
        if (order.getStatus() == SubscriptionOrderStatus.REJECTED) {
            if (reason.equals(order.getRejectionReason())) return SubscriptionOrderResponse.from(order);
            throw conflict("Reddedilmiş siparişin red nedeni değiştirilemez.");
        }
        try { order.reject(actor.getId(), reason, clock.instant()); }
        catch (IllegalArgumentException exception) { throw invalid(exception.getMessage()); }
        catch (IllegalStateException exception) { throw conflict(exception.getMessage()); }
        orders.saveAndFlush(order);
        audit.recordPlatform(order.getOrganization().getId(), AuditEntityType.SUBSCRIPTION_ORDER, order.getId(), AuditAction.DEACTIVATE,
                Map.of("referenceNumber", order.getOrderReference(), "toStatus", order.getStatus(), "reasonChanged", true));
        return SubscriptionOrderResponse.from(order);
    }

    @Transactional(readOnly = true)
    public SubscriptionReceiptStorage.ReceiptResource tenantReceipt(UUID id) {
        requireTenantCommercialRole();
        SubscriptionOrder order = orders.findByIdAndOrganizationId(id, currentUser.organizationId())
                .orElseThrow(() -> missing("Sipariş bulunamadı."));
        return receipt(order);
    }

    @Transactional(readOnly = true)
    public SubscriptionReceiptStorage.ReceiptResource platformReceipt(UUID id) {
        platformActor();
        return receipt(orders.findById(id).orElseThrow(() -> missing("Sipariş bulunamadı.")));
    }

    private SubscriptionReceiptStorage.ReceiptResource receipt(SubscriptionOrder order) {
        if (order.getReceiptStorageKey() == null) throw missing("Dekont bulunamadı.");
        return receiptStorage.read(order.getId(), order.getReceiptStorageKey(), order.getReceiptContentType(),
                order.getReceiptSizeBytes(), order.getReceiptSha256());
    }

    private SubscriptionOrder tenantOrderForUpdate(UUID id) {
        return orders.findByIdAndOrganizationIdForUpdate(id, currentUser.organizationId())
                .orElseThrow(() -> missing("Sipariş bulunamadı."));
    }

    private void requireTenantCommercialRole() {
        if (!currentUser.hasRole(UserRole.ORG_ADMIN) && !currentUser.hasRole(UserRole.MANAGER)) {
            throw new AccessDeniedException("Access denied");
        }
    }

    private PlatformUser platformActor() {
        if (!currentUser.isPlatformAdmin()) throw new AccessDeniedException("Access denied");
        return platformUsers.findById(currentUser.userId()).filter(PlatformUser::isActive)
                .orElseThrow(() -> new AccessDeniedException("Access denied"));
    }

    private void rollbackDelete(UUID orderId, SubscriptionReceiptStorage.StoredReceipt receipt) {
        if (receipt == null || !TransactionSynchronizationManager.isSynchronizationActive()) return;
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override public void afterCompletion(int status) {
                if (status != STATUS_COMMITTED) receiptStorage.delete(orderId, receipt.storageKey());
            }
        });
    }

    private static void transition(Runnable operation) {
        try { operation.run(); }
        catch (IllegalStateException exception) { throw conflict(exception.getMessage()); }
    }
    private static SubscriptionOrderException invalid(String message) { return new SubscriptionOrderException(HttpStatus.BAD_REQUEST, message); }
    private static SubscriptionOrderException conflict(String message) { return new SubscriptionOrderException(HttpStatus.CONFLICT, message); }
    private static SubscriptionOrderException missing(String message) { return new SubscriptionOrderException(HttpStatus.NOT_FOUND, message); }
}
