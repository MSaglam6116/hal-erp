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

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorResponse> handleValidation(MethodArgumentNotValidException exception,
                                                              HttpServletRequest request) {
        Map<String, String> errors = new LinkedHashMap<>();
        exception.getBindingResult().getFieldErrors().forEach(error ->
                errors.putIfAbsent(error.getField(), error.getDefaultMessage()));
        return response(HttpStatus.BAD_REQUEST, "Request validation failed", request, errors);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException exception,
                                                                HttpServletRequest request) {
        return response(HttpStatus.BAD_REQUEST,
                "Invalid value for " + exception.getName(), request, Map.of());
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
