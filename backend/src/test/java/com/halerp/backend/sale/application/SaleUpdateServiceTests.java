package com.halerp.backend.sale.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.*;
import com.halerp.backend.commercial.application.*;
import com.halerp.backend.commercial.persistence.SaleChargeRepository;
import com.halerp.backend.customer.domain.Customer;
import com.halerp.backend.customer.application.CustomerRiskService;
import com.halerp.backend.customer.persistence.CustomerRepository;
import com.halerp.backend.financial.application.FinancialLedgerService;
import com.halerp.backend.inventory.persistence.*;
import com.halerp.backend.organization.domain.*;
import com.halerp.backend.organization.persistence.BranchRepository;
import com.halerp.backend.product.domain.Product;
import com.halerp.backend.product.persistence.ProductRepository;
import com.halerp.backend.sale.api.dto.*;
import com.halerp.backend.sale.domain.*;
import com.halerp.backend.sale.persistence.*;
import com.halerp.backend.shared.domain.UnitOfMeasure;
import com.halerp.backend.shared.security.*;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class SaleUpdateServiceTests {
    private final SaleRepository saleRepository = mock(SaleRepository.class);
    private final SaleItemRepository itemRepository = mock(SaleItemRepository.class);
    private final SaleItemLotAllocationRepository allocationRepository = mock(SaleItemLotAllocationRepository.class);
    private final BranchRepository branchRepository = mock(BranchRepository.class);
    private final CustomerRepository customerRepository = mock(CustomerRepository.class);
    private final ProductRepository productRepository = mock(ProductRepository.class);
    private final LotRepository lotRepository = mock(LotRepository.class);
    private final InventoryMovementRepository movementRepository = mock(InventoryMovementRepository.class);
    private final SaleChargeRepository chargeRepository = mock(SaleChargeRepository.class);
    private final CommercialRuleResolver ruleResolver = mock(CommercialRuleResolver.class);
    private final CommercialChargeCalculationService calculationService = mock(CommercialChargeCalculationService.class);
    private final ManualCommercialRuleService manualRuleService = mock(ManualCommercialRuleService.class);
    private final FinancialLedgerService financialLedgerService = mock(FinancialLedgerService.class);
    private final AuditService auditService = mock(AuditService.class);
    private final CurrentUser currentUser = mock(CurrentUser.class);
    private final AccessControlService accessControl = mock(AccessControlService.class);
    private final CustomerRiskService customerRiskService=mock(CustomerRiskService.class);
    private final com.halerp.backend.settlement.application.ProducerSettlementService producerSettlementService =
            mock(com.halerp.backend.settlement.application.ProducerSettlementService.class);
    private final SaleService service = new SaleService(saleRepository, itemRepository, allocationRepository,
            branchRepository, customerRepository, productRepository, lotRepository, movementRepository,
            chargeRepository, ruleResolver, calculationService, manualRuleService, financialLedgerService, auditService,
            currentUser, accessControl, customerRiskService, producerSettlementService);

    @Test
    void replacesDraftHeaderCustomerAndItemsAndRecalculatesTotalsWithoutOperationalEffects() {
        Fixture fixture = allowDraft();
        Instant createdAt = Instant.parse("2026-08-01T10:00:00Z");
        when(fixture.sale().getCreatedAt()).thenReturn(createdAt);
        UpdateSaleRequest request = request(fixture.customerId(), " sat-002 ", LocalDate.of(2026, 8, 28),
                "Updated note", List.of(item(fixture.productId(), "12.000", "31.0000")));

        SaleResponse response = service.update(fixture.saleId(), request);

        verify(fixture.sale()).updateDraft(fixture.customer(), request.saleDate(), "Updated note",
                new BigDecimal("372.00"));
        verify(itemRepository).deleteDraftItemsBySaleId(fixture.saleId());
        ArgumentCaptor<List<SaleItem>> items = listCaptor();
        verify(itemRepository).saveAll(items.capture());
        assertThat(items.getValue()).singleElement().satisfies(saved -> {
            assertThat(saved.getProduct()).isSameAs(fixture.product());
            assertThat(saved.getQuantity()).isEqualByComparingTo("12.000");
            assertThat(saved.getUnitPrice()).isEqualByComparingTo("31.0000");
            assertThat(saved.getLineTotal()).isEqualByComparingTo("372.00");
        });
        assertThat(response.id()).isEqualTo(fixture.saleId());
        assertThat(response.createdAt()).isEqualTo(createdAt);
        assertThat(response.status()).isEqualTo(SaleStatus.DRAFT);
        assertThat(response.subtotal()).isEqualByComparingTo("372.00");
        assertThat(response.chargeTotal()).isEqualByComparingTo("0.00");
        assertThat(response.totalAmount()).isEqualByComparingTo("372.00");
        assertThat(response.items()).allSatisfy(saved -> assertThat(saved.allocations()).isEmpty());
        assertThat(response.charges()).isEmpty();
        verify(auditService).record(fixture.organizationId(), fixture.branchId(), AuditEntityType.SALE,
                fixture.saleId(), AuditAction.UPDATE, Map.of("saleNumber", "SAT-002", "itemCount", 1,"manualRuleCount",0));
        verifyNoInteractions(allocationRepository, lotRepository, movementRepository, chargeRepository,
                ruleResolver, calculationService, financialLedgerService);
    }

    @Test
    void recalculatesEveryLineAndSubtotalServerSide() {
        Fixture fixture = allowDraft();
        when(fixture.sale().getSubtotal()).thenReturn(new BigDecimal("22.22"));
        when(fixture.sale().getTotalAmount()).thenReturn(new BigDecimal("22.22"));
        Product second = product(fixture.organization(), UnitOfMeasure.PIECE);
        when(productRepository.findAllById(any())).thenReturn(List.of(fixture.product(), second));
        var response = service.update(fixture.saleId(), request(fixture.customerId(), "SAT-2", LocalDate.now(), null,
                List.of(item(fixture.productId(), "1.555", "10.0000"),
                        new CreateSaleItemRequest(second.getId(), new BigDecimal("2.000"), UnitOfMeasure.PIECE,
                                new BigDecimal("3.3333"), null))));
        assertThat(response.items()).extracting(SaleItemResponse::lineTotal)
                .containsExactly(new BigDecimal("15.55"), new BigDecimal("6.67"));
        assertThat(response.subtotal()).isEqualByComparingTo("22.22");
    }

    @Test
    void rejectsDuplicateProductOrUnitMismatchBeforeReplacement() {
        Fixture fixture = allowDraft();
        var duplicate = item(fixture.productId(), "1", "2");
        assertThatThrownBy(() -> service.update(fixture.saleId(), request(fixture.customerId(), "SAT-2",
                LocalDate.now(), null, List.of(duplicate, duplicate))))
                .isInstanceOf(DuplicateSaleItemException.class);
        var wrongUnit = new CreateSaleItemRequest(fixture.productId(), BigDecimal.ONE, UnitOfMeasure.PIECE,
                BigDecimal.ONE, null);
        assertThatThrownBy(() -> service.update(fixture.saleId(), request(fixture.customerId(), "SAT-2",
                LocalDate.now(), null, List.of(wrongUnit))))
                .isInstanceOf(SaleProductUnitMismatchException.class);
        verifyNoInteractions(itemRepository, auditService);
    }

    @Test
    void updatingDraftPreservesOriginalNumberAndDoesNotAllocateOrCheckAnotherNumber() {
        Fixture fixture = allowDraft();
        var response = service.update(fixture.saleId(), request(fixture.customerId(), "unused",
                LocalDate.now(), null, List.of(item(fixture.productId(), "1", "2"))));
        assertThat(response.saleNumber()).isEqualTo("SAT-002");
        verify(saleRepository, never()).existsByBranchIdAndSaleNumberAndIdNot(any(), any(), any());
        assertThat(UpdateSaleRequest.class.getRecordComponents()).extracting(java.lang.reflect.RecordComponent::getName)
                .doesNotContain("saleNumber");
    }

    @Test
    void rejectsInactiveOrCrossTenantCustomerAndProduct() {
        Fixture fixture = allowDraft();
        when(fixture.customer().isActive()).thenReturn(false);
        assertRejected(fixture, InactiveSaleMasterDataException.class);
        when(fixture.customer().isActive()).thenReturn(true);
        Organization other = mock(Organization.class); when(other.getId()).thenReturn(UUID.randomUUID());
        when(fixture.customer().getOrganization()).thenReturn(other);
        assertRejected(fixture, AccessDeniedException.class);
        when(fixture.customer().getOrganization()).thenReturn(fixture.organization());
        when(fixture.product().isActive()).thenReturn(false);
        assertRejected(fixture, InactiveSaleMasterDataException.class);
        when(fixture.product().isActive()).thenReturn(true);
        when(fixture.product().getOrganization()).thenReturn(other);
        assertRejected(fixture, AccessDeniedException.class);
        verifyNoInteractions(itemRepository, auditService);
    }

    @Test void blockedRiskRejectsDraftUpdateBeforeAnyMutationOrAudit(){Fixture fixture=allowDraft();doThrow(new com.halerp.backend.customer.application.CustomerRiskBlockedException()).when(customerRiskService).requireSaleAllowed(eq(fixture.customer()),any());assertThatThrownBy(()->service.update(fixture.saleId(),request(fixture.customerId(),"SAT-2",LocalDate.now(),null,List.of(item(fixture.productId(),"1","2"))))).isInstanceOf(com.halerp.backend.customer.application.CustomerRiskBlockedException.class);verifyNoInteractions(itemRepository,auditService);verify(fixture.sale(),never()).updateDraft(any(),any(),any(),any());}

    @Test
    void completedAndCancelledSalesAreRecheckedAfterLock() {
        for (SaleStatus status : List.of(SaleStatus.COMPLETED, SaleStatus.CANCELLED)) {
            reset(saleRepository, itemRepository, customerRepository, productRepository, auditService,
                    currentUser, accessControl);
            Fixture fixture = allowDraft(); when(fixture.sale().getStatus()).thenReturn(status);
            assertThatThrownBy(() -> service.update(fixture.saleId(), request(fixture.customerId(), "SAT-2",
                    LocalDate.now(), null, List.of(item(fixture.productId(), "1", "2")))))
                    .isInstanceOf(InvalidSaleStateException.class);
            verify(saleRepository).findByIdForUpdate(fixture.saleId());
            verifyNoInteractions(itemRepository, auditService);
        }
    }

    @Test
    void missingSaleIsNotFoundAndCrossOrganizationOrBranchSaleIsForbidden() {
        UUID missing = UUID.randomUUID();
        assertThatThrownBy(() -> service.update(missing, request(UUID.randomUUID(), "SAT-2", LocalDate.now(),
                null, List.of(item(UUID.randomUUID(), "1", "2")))))
                .isInstanceOf(SaleNotFoundException.class);
        Fixture fixture = allowDraft(); when(currentUser.organizationId()).thenReturn(UUID.randomUUID());
        assertThatThrownBy(() -> service.update(fixture.saleId(), request(fixture.customerId(), "SAT-2",
                LocalDate.now(), null, List.of(item(fixture.productId(), "1", "2")))))
                .isInstanceOf(AccessDeniedException.class);
        when(currentUser.organizationId()).thenReturn(fixture.organizationId());
        when(accessControl.branch(fixture.branchId())).thenReturn(false);
        assertThatThrownBy(() -> service.update(fixture.saleId(), request(fixture.customerId(), "SAT-2",
                LocalDate.now(), null, List.of(item(fixture.productId(), "1", "2")))))
                .isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(itemRepository, auditService);
    }

    @Test
    void updateRequestRetainsRequiredQuantityAndPriceConstraints() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var validator = factory.getValidator(); UUID id = UUID.randomUUID();
            var invalidItem = new CreateSaleItemRequest(id, BigDecimal.ZERO, UnitOfMeasure.KG,
                    new BigDecimal("1.00001"), null);
            var violations = validator.validate(new UpdateSaleRequest(id, null, null,
                    List.of(invalidItem),Set.of()));
            assertThat(violations).extracting(value -> value.getPropertyPath().toString())
                    .contains("saleDate", "items[0].quantity", "items[0].unitPrice");
        }
    }

    private void assertRejected(Fixture fixture, Class<? extends Throwable> type) {
        assertThatThrownBy(() -> service.update(fixture.saleId(), request(fixture.customerId(), "SAT-2",
                LocalDate.now(), null, List.of(item(fixture.productId(), "1", "2")))))
                .isInstanceOf(type);
    }

    private Fixture allowDraft() {
        UUID saleId = UUID.randomUUID(), organizationId = UUID.randomUUID(), branchId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID(), productId = UUID.randomUUID();
        Sale sale = mock(Sale.class); Organization organization = mock(Organization.class);
        Company company = mock(Company.class); Branch branch = mock(Branch.class);
        Customer customer = mock(Customer.class); Product product = mock(Product.class);
        when(saleRepository.findByIdForUpdate(saleId)).thenReturn(Optional.of(sale));
        when(sale.getId()).thenReturn(saleId); when(sale.getStatus()).thenReturn(SaleStatus.DRAFT);
        when(sale.getOrganization()).thenReturn(organization); when(sale.getCompany()).thenReturn(company);
        when(sale.getBranch()).thenReturn(branch); when(sale.getCustomer()).thenReturn(customer);
        when(sale.getSaleNumber()).thenReturn("SAT-002"); when(sale.getSaleDate()).thenReturn(LocalDate.now());
        when(sale.getSubtotal()).thenReturn(new BigDecimal("372.00"));
        when(sale.getChargeTotal()).thenReturn(new BigDecimal("0.00"));
        when(sale.getTotalAmount()).thenReturn(new BigDecimal("372.00"));
        when(organization.getId()).thenReturn(organizationId); when(organization.isActive()).thenReturn(true);
        when(company.getId()).thenReturn(UUID.randomUUID()); when(company.isActive()).thenReturn(true);
        when(branch.getId()).thenReturn(branchId); when(branch.isActive()).thenReturn(true);
        when(currentUser.organizationId()).thenReturn(organizationId); when(accessControl.branch(branchId)).thenReturn(true);
        when(customerRepository.findByIdForUpdate(customerId)).thenReturn(Optional.of(customer));
        when(customer.getId()).thenReturn(customerId); when(customer.isActive()).thenReturn(true);
        when(customer.getOrganization()).thenReturn(organization);
        when(productRepository.findAllById(any())).thenReturn(List.of(product));
        when(product.getId()).thenReturn(productId); when(product.isActive()).thenReturn(true);
        when(product.getOrganization()).thenReturn(organization); when(product.getDefaultUnit()).thenReturn(UnitOfMeasure.KG);
        return new Fixture(saleId, organizationId, branchId, customerId, productId, sale, organization,
                customer, product);
    }

    private static Product product(Organization organization, UnitOfMeasure unit) {
        Product product = mock(Product.class); when(product.getId()).thenReturn(UUID.randomUUID());
        when(product.isActive()).thenReturn(true); when(product.getOrganization()).thenReturn(organization);
        when(product.getDefaultUnit()).thenReturn(unit); return product;
    }
    private static UpdateSaleRequest request(UUID customerId, String number, LocalDate date, String notes,
                                             List<CreateSaleItemRequest> items) {
        return new UpdateSaleRequest(customerId, date, notes, items,Set.of());
    }
    private static CreateSaleItemRequest item(UUID productId, String quantity, String price) {
        return new CreateSaleItemRequest(productId, new BigDecimal(quantity), UnitOfMeasure.KG,
                new BigDecimal(price), "Updated item");
    }
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static ArgumentCaptor<List<SaleItem>> listCaptor() {
        return (ArgumentCaptor) ArgumentCaptor.forClass(List.class);
    }
    private record Fixture(UUID saleId, UUID organizationId, UUID branchId, UUID customerId, UUID productId,
                           Sale sale, Organization organization, Customer customer, Product product) {}
}
