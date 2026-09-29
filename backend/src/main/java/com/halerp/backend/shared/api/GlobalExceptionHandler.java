package com.halerp.backend.shared.api;

import com.halerp.backend.auth.application.InvalidCredentialsException;
import com.halerp.backend.shared.application.InvalidDateRangeException;
import com.halerp.backend.audit.application.InvalidAuditFilterException;
import com.halerp.backend.commercial.application.*;
import com.halerp.backend.customer.application.CustomerNotFoundException;
import com.halerp.backend.customer.application.CustomerRiskBlockedException;
import com.halerp.backend.customer.application.InvalidCustomerRiskRequestException;
import com.halerp.backend.financial.application.*;
import com.halerp.backend.organization.application.BranchNotFoundException;
import com.halerp.backend.organization.application.CompanyNotFoundException;
import com.halerp.backend.organization.application.DuplicateBranchCodeException;
import com.halerp.backend.organization.application.DuplicateOrganizationCodeException;
import com.halerp.backend.organization.application.OrganizationNotFoundException;
import com.halerp.backend.organization.application.OrganizationStructureConflictException;
import com.halerp.backend.operational.application.*;
import com.halerp.backend.onboarding.application.OnboardingImportException;
import com.halerp.backend.inventory.application.LotNotFoundException;
import com.halerp.backend.inventory.application.InventoryTenantBoundaryException;
import com.halerp.backend.inventory.application.InvalidInventoryMovementFilterException;
import com.halerp.backend.inventory.application.StockAdjustmentConflictException;
import com.halerp.backend.inventory.application.StockAdjustmentNotFoundException;
import com.halerp.backend.inventory.application.StockTransferNotFoundException;
import com.halerp.backend.inventory.application.StockTransferConflictException;
import com.halerp.backend.producer.application.ProducerNotFoundException;
import com.halerp.backend.platform.application.PlatformProvisioningConflictException;
import com.halerp.backend.product.application.DuplicateProductCodeException;
import com.halerp.backend.product.application.ProductNotFoundException;
import com.halerp.backend.product.application.ProductUnitChangeConflictException;
import com.halerp.backend.product.application.ProductCatalogException;
import com.halerp.backend.product.application.InvalidProductImageException;
import com.halerp.backend.product.application.ProductImageNotFoundException;
import com.halerp.backend.product.application.ProductMediaStorageException;
import com.halerp.backend.receiving.application.DuplicateReceiptNumberException;
import com.halerp.backend.consignment.application.ConsignmentReceiptNotFoundException;
import com.halerp.backend.consignment.application.ConsignmentReceiptConflictException;
import com.halerp.backend.consignment.application.InvalidConsignmentReceiptStateException;
import com.halerp.backend.settlement.application.ProducerSettlementNotFoundException;
import com.halerp.backend.settlement.application.ProducerSettlementConflictException;
import com.halerp.backend.settlement.application.InvalidProducerSettlementStateException;
import com.halerp.backend.hks.application.HksResourceNotFoundException;
import com.halerp.backend.hks.application.HksConfigurationConflictException;
import com.halerp.backend.hks.integration.security.HksKeyUnavailableException;
import com.halerp.backend.einvoice.application.EInvoiceResourceNotFoundException;
import com.halerp.backend.einvoice.application.EInvoiceConfigurationConflictException;
import com.halerp.backend.einvoice.integration.security.EInvoiceKeyUnavailableException;
import com.halerp.backend.organization.application.OperatingModeViolationException;
import com.halerp.backend.receiving.application.GoodsReceiptNotFoundException;
import com.halerp.backend.receiving.application.GoodsReceiptReversalConflictException;
import com.halerp.backend.receiving.application.InactiveMasterDataException;
import com.halerp.backend.receiving.application.DuplicateReceiptItemException;
import com.halerp.backend.receiving.application.InvalidGoodsReceiptStateException;
import com.halerp.backend.receiving.application.InvalidWeightException;
import com.halerp.backend.receiving.application.ProductUnitMismatchException;
import com.halerp.backend.receiving.application.ReceiptCompletionConflictException;
import com.halerp.backend.receiving.application.TenantBoundaryViolationException;
import com.halerp.backend.sale.application.*;
import com.halerp.backend.subscription.application.*;
import com.halerp.backend.report.application.ReportExportLimitException;
import com.halerp.backend.report.application.InvalidReportRequestException;
import com.halerp.backend.user.application.*;
import com.halerp.backend.treasury.application.*;
import jakarta.servlet.ServletException;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.ErrorResponse;
import tools.jackson.core.JacksonException;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(InsufficientStockException.class)
    public ResponseEntity<ApiErrorResponse> handleInsufficientStock(InsufficientStockException exception,
                                                                   HttpServletRequest request) {
        org.slf4j.LoggerFactory.getLogger(GlobalExceptionHandler.class).debug("{}", exception.getMessage());
        return ResponseEntity.status(HttpStatus.CONFLICT).body(new ApiErrorResponse(Instant.now(), 409,
                "Yetersiz stok", exception.userMessage(), request.getRequestURI(), Map.of(), "INSUFFICIENT_STOCK",
                Map.of("productLabel", exception.getProductLabel(), "unit", exception.getUnit().name(),
                        "requested", exception.getRequested().toPlainString(),
                        "available", exception.getAvailable().toPlainString())));
    }

    @ExceptionHandler(com.halerp.backend.platform.application.PlatformCatalogException.class)
    public ResponseEntity<ApiErrorResponse> handlePlatformCatalog(
            com.halerp.backend.platform.application.PlatformCatalogException exception, HttpServletRequest request) {
        return response(exception.getStatus(), exception.getMessage(), request, Map.of());
    }

    @ExceptionHandler(com.halerp.backend.subscription.application.SubscriptionOrderException.class)
    public ResponseEntity<ApiErrorResponse> handleSubscriptionOrder(
            com.halerp.backend.subscription.application.SubscriptionOrderException exception, HttpServletRequest request) {
        return response(exception.getStatus(), exception.getMessage(), request, Map.of());
    }

    @ExceptionHandler({
            OrganizationNotFoundException.class, TreasuryNotFoundException.class,
            CompanyNotFoundException.class,
            BranchNotFoundException.class,
            CustomerNotFoundException.class,
            CollectionNotFoundException.class,
            ProducerPaymentNotFoundException.class,
            ProducerNotFoundException.class,
            ProductNotFoundException.class,
            ProductImageNotFoundException.class,
            GoodsReceiptNotFoundException.class,
            ConsignmentReceiptNotFoundException.class,
            ProducerSettlementNotFoundException.class,
            HksResourceNotFoundException.class,
            EInvoiceResourceNotFoundException.class,
            LotNotFoundException.class,
            StockAdjustmentNotFoundException.class,
            StockTransferNotFoundException.class,
            SaleNotFoundException.class,
            CommercialChargeDefinitionNotFoundException.class,
            UserNotFoundException.class, OperationalNotFoundException.class,
            SubscriptionNotFoundException.class
    })
    public ResponseEntity<ApiErrorResponse> handleNotFound(RuntimeException exception,
                                                            HttpServletRequest request) {
        return response(HttpStatus.NOT_FOUND, exception.getMessage(), request, Map.of());
    }

    @ExceptionHandler({
            DuplicateOrganizationCodeException.class,
            DuplicateBranchCodeException.class,
            DuplicateProductCodeException.class,
            DuplicateReceiptNumberException.class,
            InvalidGoodsReceiptStateException.class,
            InactiveMasterDataException.class,
            DuplicateReceiptItemException.class,
            InvalidWeightException.class,
            ProductUnitMismatchException.class,
            ReceiptCompletionConflictException.class,
            GoodsReceiptReversalConflictException.class,
            ConsignmentReceiptConflictException.class,
            InvalidConsignmentReceiptStateException.class,
            ProducerSettlementConflictException.class,
            InvalidProducerSettlementStateException.class,
            OperatingModeViolationException.class,
            HksConfigurationConflictException.class,
            EInvoiceConfigurationConflictException.class,
            DuplicateSaleNumberException.class,
            InvalidSaleStateException.class,
            SaleProductUnitMismatchException.class,
            DuplicateSaleItemException.class,
            InactiveSaleMasterDataException.class,
            SaleCompletionConflictException.class,
            SaleCancellationConflictException.class,
            InvalidSaleAmountException.class,
            DuplicateFinancialMovementException.class,
            FinancialReversalConflictException.class,
            FinancialAmountException.class,
            MissingPurchaseCostException.class,
            InvalidFinancialTransactionStateException.class,
            InactiveFinancialMasterDataException.class,
            DuplicateCommercialChargeCodeException.class,
            InactiveCommercialOrganizationException.class,
            InactiveCommercialChargeException.class,
            DuplicateUsernameException.class,
            StockAdjustmentConflictException.class
            ,StockTransferConflictException.class, UserAccessConflictException.class,
            OrganizationStructureConflictException.class, ProductUnitChangeConflictException.class, ProductCatalogException.class, TreasuryConflictException.class
            ,InvalidManualCommercialRuleSelectionException.class, CustomerRiskBlockedException.class,ReportExportLimitException.class,
            OperationalConflictException.class, SubscriptionConflictException.class,
            PlatformProvisioningConflictException.class
    })
    public ResponseEntity<ApiErrorResponse> handleDuplicateCode(RuntimeException exception,
                                                                 HttpServletRequest request) {
        return response(HttpStatus.CONFLICT, exception.getMessage(), request, Map.of());
    }

    @ExceptionHandler(HksKeyUnavailableException.class)
    public ResponseEntity<ApiErrorResponse> handleHksKeyUnavailable(RuntimeException exception,
                                                                     HttpServletRequest request) {
        return response(HttpStatus.SERVICE_UNAVAILABLE,
                "HKS credential encryption is not configured for this deployment", request, Map.of());
    }

    @ExceptionHandler(com.halerp.backend.hks.integration.soap.HksIntegrationException.class)
    public ResponseEntity<ApiErrorResponse> handleHksIntegration(
            com.halerp.backend.hks.integration.soap.HksIntegrationException exception,
            HttpServletRequest request) {
        HttpStatus status = exception.category()
                == com.halerp.backend.hks.integration.soap.HksFailureCategory.TRANSPORT_DISABLED
                ? HttpStatus.SERVICE_UNAVAILABLE : HttpStatus.BAD_GATEWAY;
        return response(status, "HKS salt-okuma isteği tamamlanamadı (" + exception.category().name() + ")",
                request, Map.of());
    }

    @ExceptionHandler(com.halerp.backend.hks.integration.contract.HksOperationBlockedException.class)
    public ResponseEntity<ApiErrorResponse> handleHksOperationBlocked(RuntimeException exception,
                                                                       HttpServletRequest request) {
        return response(HttpStatus.FORBIDDEN, "HKS yazma işlemleri bu sürümde devre dışıdır", request, Map.of());
    }

    @ExceptionHandler(com.halerp.backend.hks.application.HksInvalidRequestException.class)
    public ResponseEntity<ApiErrorResponse> handleHksInvalidRequest(RuntimeException exception,
                                                                    HttpServletRequest request) {
        return response(HttpStatus.BAD_REQUEST, exception.getMessage(), request, Map.of());
    }

    @ExceptionHandler(com.halerp.backend.hks.application.HksModeConfirmationException.class)
    public ResponseEntity<ApiErrorResponse> handleHksModeConfirmation(RuntimeException exception,
                                                                      HttpServletRequest request) {
        return response(HttpStatus.UNAUTHORIZED, "Parola doğrulanamadı", request, Map.of());
    }

    @ExceptionHandler(EInvoiceKeyUnavailableException.class)
    public ResponseEntity<ApiErrorResponse> handleEInvoiceKeyUnavailable(RuntimeException exception,
                                                                          HttpServletRequest request) {
        return response(HttpStatus.SERVICE_UNAVAILABLE,
                "E-Invoice credential encryption is not configured for this deployment", request, Map.of());
    }

    @ExceptionHandler(com.halerp.backend.einvoice.application.port.EInvoiceProviderException.class)
    public ResponseEntity<ApiErrorResponse> handleEInvoiceProvider(
            com.halerp.backend.einvoice.application.port.EInvoiceProviderException exception,
            HttpServletRequest request) {
        HttpStatus status = exception.failureCategory()
                == com.halerp.backend.einvoice.application.port.EInvoiceProviderException.FailureCategory.TRANSPORT_DISABLED
                ? HttpStatus.SERVICE_UNAVAILABLE : HttpStatus.BAD_GATEWAY;
        return response(status, "E-belge sağlayıcı isteği tamamlanamadı ("
                + exception.failureCategory().name() + ")", request, Map.of());
    }

    @ExceptionHandler(com.halerp.backend.einvoice.application.EInvoiceConfigurationConflictException.class)
    public ResponseEntity<ApiErrorResponse> handleEInvoiceConfigurationConflict(RuntimeException exception,
                                                                                 HttpServletRequest request) {
        return response(HttpStatus.CONFLICT, exception.getMessage(), request, Map.of());
    }

    @ExceptionHandler(com.halerp.backend.einvoice.application.EInvoiceInvalidRequestException.class)
    public ResponseEntity<ApiErrorResponse> handleEInvoiceInvalidRequest(RuntimeException exception,
                                                                          HttpServletRequest request) {
        return response(HttpStatus.BAD_REQUEST, exception.getMessage(), request, Map.of());
    }

    @ExceptionHandler({InvalidCustomerRiskRequestException.class, InvalidSubscriptionRequestException.class})
    public ResponseEntity<ApiErrorResponse> handleInvalidCustomerRiskRequest(RuntimeException exception,HttpServletRequest request){return response(HttpStatus.BAD_REQUEST,exception.getMessage(),request,Map.of());}

    @ExceptionHandler(InvalidDateRangeException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidDateRange(RuntimeException exception,HttpServletRequest request){return response(HttpStatus.BAD_REQUEST,exception.getMessage(),request,Map.of());}

    @ExceptionHandler(InvalidProductImageException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidProductImage(RuntimeException exception,HttpServletRequest request){return response(HttpStatus.BAD_REQUEST,exception.getMessage(),request,Map.of());}

    @ExceptionHandler(ProductMediaStorageException.class)
    public ResponseEntity<ApiErrorResponse> handleProductMediaStorage(RuntimeException exception,HttpServletRequest request){return response(HttpStatus.INTERNAL_SERVER_ERROR,"Ürün görseli depolanamadı.",request,Map.of());}

    @ExceptionHandler(InvalidOperationalRequestException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidOperationalRequest(RuntimeException exception,HttpServletRequest request){return response(HttpStatus.BAD_REQUEST,exception.getMessage(),request,Map.of());}

    @ExceptionHandler(OnboardingImportException.class)
    public ResponseEntity<ApiErrorResponse> handleOnboardingImport(RuntimeException exception,HttpServletRequest request){return response(HttpStatus.BAD_REQUEST,exception.getMessage(),request,Map.of());}

    @ExceptionHandler(TreasuryTenantBoundaryException.class)
    public ResponseEntity<ApiErrorResponse> handleTreasuryTenantBoundary(RuntimeException exception, HttpServletRequest request) {
        return response(HttpStatus.FORBIDDEN, exception.getMessage(), request, Map.of());
    }

    @ExceptionHandler(InvalidCommercialChargeConfigurationException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidCommercialConfiguration(RuntimeException exception,
                                                                                  HttpServletRequest request) {
        return response(HttpStatus.BAD_REQUEST, exception.getMessage(), request, Map.of());
    }

    @ExceptionHandler(InvalidAuditFilterException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidAuditFilter(RuntimeException exception,
                                                                      HttpServletRequest request) {
        return response(HttpStatus.BAD_REQUEST, exception.getMessage(), request, Map.of());
    }

    @ExceptionHandler(InvalidReportRequestException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidReport(RuntimeException exception,HttpServletRequest request){return response(HttpStatus.BAD_REQUEST,exception.getMessage(),request,Map.of());}

    @ExceptionHandler(TreasuryRequestException.class)
    public ResponseEntity<ApiErrorResponse> handleTreasuryRequest(RuntimeException exception, HttpServletRequest request) {
        return response(HttpStatus.BAD_REQUEST, exception.getMessage(), request, Map.of());
    }

    @ExceptionHandler(InvalidInventoryMovementFilterException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidInventoryMovementFilter(RuntimeException exception,
                                                                                  HttpServletRequest request) {
        return response(HttpStatus.BAD_REQUEST, exception.getMessage(), request, Map.of());
    }

    @ExceptionHandler({InvalidUserBranchException.class, InvalidPasswordException.class})
    public ResponseEntity<ApiErrorResponse> handleInvalidUserRequest(RuntimeException exception,
                                                                     HttpServletRequest request) {
        return response(HttpStatus.BAD_REQUEST, exception.getMessage(), request, Map.of());
    }

    @ExceptionHandler(InvalidCredentialsException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidCredentials(RuntimeException exception,
                                                                      HttpServletRequest request) {
        return response(HttpStatus.UNAUTHORIZED, "Invalid credentials", request, Map.of());
    }

    @ExceptionHandler(CommercialChargeTenantBoundaryException.class)
    public ResponseEntity<ApiErrorResponse> handleCommercialTenantBoundary(RuntimeException exception,
                                                                           HttpServletRequest request) {
        return response(HttpStatus.BAD_REQUEST, exception.getMessage(), request, Map.of());
    }

    @ExceptionHandler(FinancialTenantBoundaryException.class)
    public ResponseEntity<ApiErrorResponse> handleFinancialTenantBoundary(FinancialTenantBoundaryException exception,
                                                                           HttpServletRequest request) {
        return response(HttpStatus.BAD_REQUEST, exception.getMessage(), request, Map.of());
    }

    @ExceptionHandler(SaleTenantBoundaryViolationException.class)
    public ResponseEntity<ApiErrorResponse> handleSaleTenantBoundary(SaleTenantBoundaryViolationException exception,
                                                                      HttpServletRequest request) {
        return response(HttpStatus.BAD_REQUEST, exception.getMessage(), request, Map.of());
    }

    @ExceptionHandler(TenantBoundaryViolationException.class)
    public ResponseEntity<ApiErrorResponse> handleTenantBoundary(TenantBoundaryViolationException exception,
                                                                  HttpServletRequest request) {
        return response(HttpStatus.BAD_REQUEST, exception.getMessage(), request, Map.of());
    }

    @ExceptionHandler(InventoryTenantBoundaryException.class)
    public ResponseEntity<ApiErrorResponse> handleInventoryTenantBoundary(
            InventoryTenantBoundaryException exception, HttpServletRequest request) {
        return response(HttpStatus.FORBIDDEN, exception.getMessage(), request, Map.of());
    }

    @ExceptionHandler(com.halerp.backend.auth.application.TooManyLoginAttemptsException.class)
    public ResponseEntity<ApiErrorResponse> handleTooManyLogins(
            com.halerp.backend.auth.application.TooManyLoginAttemptsException exception, HttpServletRequest request) {
        long seconds = exception.retryAfterSeconds();
        String wait = seconds < 90 ? seconds + " saniye" : ((seconds + 59) / 60) + " dakika";
        HttpStatus status = HttpStatus.TOO_MANY_REQUESTS;
        return ResponseEntity.status(status).header("Retry-After", String.valueOf(seconds))
                .body(new ApiErrorResponse(Instant.now(), status.value(), status.getReasonPhrase(),
                        "Çok fazla hatalı giriş denemesi yapıldı. Lütfen " + wait + " sonra tekrar deneyin.",
                        request.getRequestURI(), Map.of(), "TOO_MANY_LOGIN_ATTEMPTS",
                        Map.of("retryAfterSeconds", String.valueOf(seconds))));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorResponse> handleValidation(MethodArgumentNotValidException exception,
                                                              HttpServletRequest request) {
        Map<String, String> errors = new LinkedHashMap<>();
        exception.getBindingResult().getFieldErrors().forEach(error ->
                errors.putIfAbsent(error.getField(), error.getDefaultMessage()));
        exception.getBindingResult().getGlobalErrors().forEach(error ->
                errors.putIfAbsent(error.getObjectName(), error.getDefaultMessage()));
        return validationResponse(request, errors);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiErrorResponse> handleUnreadableBody(HttpMessageNotReadableException exception,
                                                                  HttpServletRequest request) {
        String field = null;
        for (Throwable cause = exception; cause != null && field == null; cause = cause.getCause()) {
            if (cause instanceof JacksonException jackson && !jackson.getPath().isEmpty()) {
                field = jackson.getPath().getLast().getPropertyName();
            }
            if (cause.getCause() == cause) break;
        }
        if (field == null) {
            return validationResponse(request, Map.of(),
                    "Gönderilen veri okunamadı. Lütfen bilgileri kontrol edip tekrar deneyin.");
        }
        return validationResponse(request, Map.of(field, "Bu alan için geçerli bir değer seçin veya girin."));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiErrorResponse> handleDataIntegrity(DataIntegrityViolationException exception,
                                                                 HttpServletRequest request) {
        String constraint = null;
        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            if (cause instanceof ConstraintViolationException hibernate) {
                constraint = hibernate.getConstraintName();
                break;
            }
            if (cause.getCause() == cause) break;
        }
        // Database diagnostics can contain the entire rejected row. Never copy them into application logs;
        // HKS rows contain ciphertext and nonces which are intentionally unavailable outside persistence.
        LOG.warn("Data integrity violation on {} {} (constraint={})", request.getMethod(),
                request.getRequestURI(), constraint == null ? "unknown" : constraint);
        UniqueFieldMessages.Entry known = UniqueFieldMessages.find(constraint);
        if (known != null) return conflict(request, known.field(), known.message());
        if (exception instanceof DuplicateKeyException || (constraint != null && constraint.startsWith("uk_"))) {
            return conflict(request, null, "Bu kayıt zaten mevcut.");
        }
        return conflict(request, null,
                "İşlem mevcut kayıtlarla çakıştığı için tamamlanamadı. Sayfayı yenileyip tekrar deneyin.");
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiErrorResponse> handleUnexpected(Exception exception, HttpServletRequest request)
            throws Exception {
        // Security and Spring MVC exceptions keep their standard status mapping (401/403/404/405/415 ...).
        if (exception instanceof AccessDeniedException || exception instanceof AuthenticationException
                || exception instanceof ServletException || exception instanceof ErrorResponse) throw exception;
        String reference = UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
        LOG.error("Unhandled error [{}] on {} {}", reference, request.getMethod(), request.getRequestURI(), exception);
        HttpStatus status = HttpStatus.INTERNAL_SERVER_ERROR;
        return ResponseEntity.status(status).body(new ApiErrorResponse(Instant.now(), status.value(),
                status.getReasonPhrase(),
                "İşlem sırasında beklenmeyen bir hata oluştu. Lütfen tekrar deneyin. Sorun devam ederse destek ekibine "
                        + reference + " referansını iletin.",
                request.getRequestURI(), Map.of(), "UNEXPECTED_ERROR", Map.of("referenceId", reference)));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException exception,
                                                                HttpServletRequest request) {
        return response(HttpStatus.BAD_REQUEST,
                "Invalid value for " + exception.getName(), request, Map.of());
    }

    private static ResponseEntity<ApiErrorResponse> validationResponse(HttpServletRequest request,
                                                                        Map<String, String> errors) {
        return validationResponse(request, errors, "Lütfen işaretli alanları kontrol edip tekrar deneyin.");
    }

    private static ResponseEntity<ApiErrorResponse> validationResponse(HttpServletRequest request,
                                                                        Map<String, String> errors, String message) {
        List<ApiErrorResponse.FieldError> fieldErrors = errors.entrySet().stream()
                .map(entry -> new ApiErrorResponse.FieldError("VALIDATION_ERROR", entry.getKey(), entry.getValue()))
                .toList();
        HttpStatus status = HttpStatus.BAD_REQUEST;
        return ResponseEntity.status(status).body(new ApiErrorResponse(Instant.now(), status.value(),
                status.getReasonPhrase(), message, request.getRequestURI(), errors, "VALIDATION_ERROR", Map.of(),
                fieldErrors));
    }

    private static ResponseEntity<ApiErrorResponse> conflict(HttpServletRequest request, String field, String message) {
        HttpStatus status = HttpStatus.CONFLICT;
        Map<String, String> errors = field == null ? Map.of() : Map.of(field, message);
        List<ApiErrorResponse.FieldError> fieldErrors = field == null ? List.of()
                : List.of(new ApiErrorResponse.FieldError("DUPLICATE_VALUE", field, message));
        return ResponseEntity.status(status).body(new ApiErrorResponse(Instant.now(), status.value(),
                status.getReasonPhrase(), message, request.getRequestURI(), errors, "DUPLICATE_VALUE", Map.of(),
                fieldErrors));
    }

    private static ResponseEntity<ApiErrorResponse> response(HttpStatus status, String message,
                                                              HttpServletRequest request,
                                                              Map<String, String> validationErrors) {
        ApiErrorResponse body = new ApiErrorResponse(
                Instant.now(), status.value(), status.getReasonPhrase(), message,
                request.getRequestURI(), validationErrors);
        return ResponseEntity.status(status).body(body);
    }
}
