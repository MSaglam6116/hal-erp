package com.halerp.backend.platform.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.*;
import com.halerp.backend.platform.api.dto.*;
import com.halerp.backend.platform.domain.*;
import com.halerp.backend.platform.persistence.*;
import com.halerp.backend.shared.security.CurrentUser;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import java.time.*;
import java.util.*;
import java.util.function.Supplier;

@Service
public class PlatformCatalogService {
    public static final ZoneId BUSINESS_ZONE = com.halerp.backend.subscription.domain.SubscriptionPeriod.BUSINESS_ZONE;
    private final PlatformProductRepository products;
    private final PlatformProductPriceRepository prices;
    private final CurrentUser currentUser;
    private final AuditService audit;
    private final Clock clock;
    private final EffectivePlatformPriceService effectivePriceService;
    public PlatformCatalogService(PlatformProductRepository products, PlatformProductPriceRepository prices,
                                  CurrentUser currentUser, AuditService audit, Clock clock,
                                  EffectivePlatformPriceService effectivePriceService) {
        this.products = products; this.prices = prices; this.currentUser = currentUser; this.audit = audit;
        this.clock = clock; this.effectivePriceService = effectivePriceService;
    }
    @Transactional(readOnly = true)
    public List<PlatformProductResponse> list(boolean assignableOnly) {
        actor();
        var rows = products.findAllByDeletedAtIsNullOrderBySortOrderAscSkuAsc();
        var current = effectivePrices(rows.stream().map(PlatformProduct::getId).toList());
        return rows.stream().filter(p -> !assignableOnly || p.getStatus() == PlatformProductStatus.ACTIVE)
                .map(p -> PlatformProductResponse.from(p, current.get(p.getId()))).toList();
    }
    @Transactional
    public PlatformProductResponse create(PlatformProductRequest request) {
        UUID actor = actor();
        String sku = request.sku().trim().toUpperCase(Locale.ROOT);
        if (products.existsBySku(sku)) throw conflict("Bu SKU zaten kullanılıyor.");
        PlatformProduct product = domain(() -> new PlatformProduct(sku, request.name(), request.shortDescription(),
                request.longDescription(), request.effectiveDurationValue(), request.effectiveDurationUnit(), request.sortOrder(),
                request.visible(), actor, clock.instant()));
        save(product);
        audit.recordPlatform(null, AuditEntityType.PLATFORM_PRODUCT, product.getId(), AuditAction.CREATE,
                Map.of("code", product.getSku()));
        return PlatformProductResponse.from(product, null);
    }
    @Transactional
    public PlatformProductResponse update(UUID id, PlatformProductRequest request) {
        UUID actor = actor();
        PlatformProduct product = locked(id);
        if (request.version() == null || request.version() != product.getVersion()) throw conflict("Paket başka bir işlemle değişti. Listeyi yenileyin.");
        if (products.existsBySkuAndIdNot(request.sku().trim().toUpperCase(Locale.ROOT), id)) throw conflict("Bu SKU zaten kullanılıyor.");
        domain(() -> { product.update(request.sku(), request.name(), request.shortDescription(), request.longDescription(),
                request.effectiveDurationValue(), request.effectiveDurationUnit(), request.sortOrder(), request.visible(), actor,
                clock.instant()); return product; });
        save(product);
        audit.recordPlatform(null, AuditEntityType.PLATFORM_PRODUCT, id, AuditAction.UPDATE, Map.of("code", product.getSku()));
        return response(product);
    }
    @Transactional
    public PlatformProductResponse changeStatus(UUID id, PlatformProductStatus status) {
        UUID actor = actor(); PlatformProduct product = locked(id);
        if (status == PlatformProductStatus.ACTIVE) requirePrice(id);
        var previous = product.getStatus();
        domain(() -> { product.changeStatus(status, actor, clock.instant()); return product; });
        save(product);
        audit.recordPlatform(null, AuditEntityType.PLATFORM_PRODUCT, id,
                status == PlatformProductStatus.ACTIVE ? AuditAction.ACTIVATE : AuditAction.DEACTIVATE,
                Map.of("fromStatus", previous, "toStatus", status, "code", product.getSku()));
        return response(product);
    }
    @Transactional
    public void removeDraft(UUID id) {
        UUID actor = actor(); PlatformProduct product = locked(id);
        domain(() -> { product.removeDraft(actor, clock.instant()); return product; });
        save(product);
        audit.recordPlatform(null, AuditEntityType.PLATFORM_PRODUCT, id, AuditAction.DEACTIVATE,
                Map.of("type", "DRAFT_REMOVED", "code", product.getSku()));
    }
    @Transactional(readOnly = true)
    public List<PlatformPriceResponse> history(UUID id) {
        actor();
        products.findByIdAndDeletedAtIsNull(id).orElseThrow(() -> missing());
        return prices.findAllByProductIdOrderByValidFromDesc(id).stream().map(PlatformPriceResponse::from).toList();
    }
    @Transactional
    public PlatformPriceResponse addPrice(UUID id, PlatformPriceRequest request) {
        UUID actor = actor(); PlatformProduct product = locked(id);
        domain(() -> { product.requireMutable(); return product; });
        if (request.validFrom() == null || request.validFrom().isBefore(today())) throw invalid("Geçmiş tarihli fiyat tanımlanamaz.");
        PlatformProductPrice price = domain(() -> new PlatformProductPrice(id, request.netAmount(), request.vatRate(),
                request.currency(), request.validFrom(), request.validUntil(), actor, clock.instant()));
        for (var existing : prices.findAllByProductIdOrderByValidFromDesc(id)) {
            if (!existing.overlaps(request.validFrom(), request.validUntil())) continue;
            if (existing.getValidUntil() != null || !request.validFrom().isAfter(existing.getValidFrom())) {
                throw conflict("Fiyat dönemi mevcut bir dönemle çakışıyor. Daha sonraki bir geçerlilik tarihi seçin.");
            }
            existing.closeAt(request.validFrom());
        }
        prices.flush();
        prices.saveAndFlush(price);
        audit.recordPlatform(null, AuditEntityType.PLATFORM_PRODUCT_PRICE, price.getId(), AuditAction.CREATE,
                Map.of("code", product.getSku(), "amount", price.getNetAmount(), "validFrom", price.getValidFrom().toString()));
        return PlatformPriceResponse.from(price);
    }
    @Transactional(readOnly = true)
    public AssignmentPreview preview(UUID productId, Instant startsAt) {
        actor();
        var product = products.findByIdAndDeletedAtIsNull(productId).orElseThrow(() -> missing());
        validateAssignable(product);
        var price = requirePrice(productId);
        return new AssignmentPreview(PlatformProductResponse.from(product, price), startsAt,
                endAt(startsAt, product.getDurationValue(), product.getDurationUnit()));
    }
    /** Internal use inside an atomic assignment, including the explicitly enabled operator provisioning workflow. */
    @Transactional(propagation = Propagation.MANDATORY)
    public Assignment assign(UUID productId) {
        PlatformProduct product = locked(productId); validateAssignable(product);
        PlatformProductPrice price = requirePrice(productId);
        product.markSold(clock.instant());
        return new Assignment(product, price);
    }
    public static Instant endAt(Instant startsAt, int durationValue,
                                com.halerp.backend.subscription.domain.SubscriptionDurationUnit durationUnit) {
        return com.halerp.backend.subscription.domain.SubscriptionPeriod.endAt(startsAt, durationValue, durationUnit);
    }
    public static Instant endAt(Instant startsAt, int months) {
        return endAt(startsAt, months, com.halerp.backend.subscription.domain.SubscriptionDurationUnit.MONTHS);
    }
    private void validateAssignable(PlatformProduct product) {
        if (product.getStatus() != PlatformProductStatus.ACTIVE || product.getDurationValue() == null
                || product.getDurationUnit() == null) throw conflict("Yeni abonelik için aktif bir paket seçin.");
    }
    private Map<UUID, PlatformProductPrice> effectivePrices(List<UUID> ids) {
        try { return effectivePriceService.current(ids); }
        catch (IllegalStateException exception) { throw conflict(exception.getMessage()); }
    }
    private PlatformProductPrice requirePrice(UUID id) {
        var price = effectivePrices(List.of(id)).get(id);
        if (price == null) throw conflict("Paketin bugün için geçerli fiyatı bulunmuyor.");
        return price;
    }
    private PlatformProductResponse response(PlatformProduct p) { return PlatformProductResponse.from(p, effectivePrices(List.of(p.getId())).get(p.getId())); }
    private LocalDate today() { return effectivePriceService.today(); }
    private PlatformProduct locked(UUID id) { return products.findForUpdate(id).orElseThrow(() -> missing()); }
    private UUID actor() { if (!currentUser.isPlatformAdmin()) throw new AccessDeniedException("Access denied"); return currentUser.userId(); }
    private void save(PlatformProduct p) { try { products.saveAndFlush(p); } catch (DataIntegrityViolationException e) { throw conflict("Paket bilgileri mevcut kayıtla çakışıyor."); } }
    private static <T> T domain(Supplier<T> operation) {
        try { return operation.get(); }
        catch (IllegalStateException e) { throw conflict(e.getMessage()); }
        catch (IllegalArgumentException | ArithmeticException e) { throw invalid(e.getMessage()); }
    }
    private static PlatformCatalogException missing() { return new PlatformCatalogException(HttpStatus.NOT_FOUND, "Paket bulunamadı."); }
    private static PlatformCatalogException conflict(String message) { return new PlatformCatalogException(HttpStatus.CONFLICT, message); }
    private static PlatformCatalogException invalid(String message) { return new PlatformCatalogException(HttpStatus.BAD_REQUEST, message); }
    public record Assignment(PlatformProduct product, PlatformProductPrice price) {}
    public record AssignmentPreview(PlatformProductResponse product, Instant startsAt, Instant endsAt) {}
}
