package com.halerp.backend.masterdata;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.*;
import com.halerp.backend.customer.api.CustomerController;
import com.halerp.backend.customer.api.dto.UpdateCustomerRequest;
import com.halerp.backend.customer.application.CustomerService;
import com.halerp.backend.customer.domain.*;
import com.halerp.backend.customer.persistence.CustomerRepository;
import com.halerp.backend.inventory.persistence.*;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.organization.persistence.OrganizationRepository;
import com.halerp.backend.producer.api.ProducerController;
import com.halerp.backend.producer.api.dto.UpdateProducerRequest;
import com.halerp.backend.producer.application.ProducerService;
import com.halerp.backend.producer.domain.*;
import com.halerp.backend.producer.persistence.ProducerRepository;
import com.halerp.backend.product.api.ProductController;
import com.halerp.backend.product.api.dto.UpdateProductRequest;
import com.halerp.backend.product.application.*;
import com.halerp.backend.product.domain.Product;
import com.halerp.backend.product.persistence.ProductRepository;
import com.halerp.backend.receiving.persistence.GoodsReceiptItemRepository;
import com.halerp.backend.sale.persistence.SaleItemRepository;
import com.halerp.backend.shared.domain.UnitOfMeasure;
import com.halerp.backend.shared.security.CurrentUser;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.test.util.ReflectionTestUtils;

import java.lang.reflect.Method;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class MasterDataCorrectionServiceTests {
    private final OrganizationRepository organizations=mock(OrganizationRepository.class); private final CurrentUser current=mock(CurrentUser.class); private final AuditService audit=mock(AuditService.class);
    private final CustomerRepository customers=mock(CustomerRepository.class); private final ProducerRepository producers=mock(ProducerRepository.class); private final ProductRepository products=mock(ProductRepository.class);
    private final GoodsReceiptItemRepository receiptItems=mock(GoodsReceiptItemRepository.class); private final SaleItemRepository saleItems=mock(SaleItemRepository.class); private final InventoryMovementRepository movements=mock(InventoryMovementRepository.class); private final LotRepository lots=mock(LotRepository.class); private final StockAdjustmentRepository adjustments=mock(StockAdjustmentRepository.class); private final StockTransferItemRepository transferItems=mock(StockTransferItemRepository.class);
    private final ProductCatalogService catalog=mock(ProductCatalogService.class);

    @Test void customerUpdatesOnlyEditableFieldsAndAuditsNamesWithoutValues(){Organization org=organization();Customer row=new Customer(org,CustomerType.INDIVIDUAL,"Old","12345678901",null,null,null,null,null,null,null);id(row);when(current.organizationId()).thenReturn(org.getId());when(customers.findByIdForUpdate(row.getId())).thenReturn(Optional.of(row));when(customers.saveAndFlush(row)).thenReturn(row);
        new CustomerService(customers,organizations,current,audit,mock(com.halerp.backend.customer.application.CustomerRiskService.class)).update(row.getId(),new UpdateCustomerRequest(" New "," Office "," 555 "," USER@EXAMPLE.COM "," City ",null," Address "));
        assertThat(row.getName()).isEqualTo("New");assertThat(row.getNationalId()).isEqualTo("12345678901");assertThat(row.getEmail()).isEqualTo("user@example.com");
        verify(audit).record(eq(org.getId()),isNull(),eq(AuditEntityType.CUSTOMER),eq(row.getId()),eq(AuditAction.UPDATE),argThat(metadata->metadata.containsKey("changedFields")&&!metadata.toString().contains("555")&&!metadata.toString().contains("example.com")));
    }
    @Test void producerNoOpDoesNotSaveOrAuditAndInactiveRecordCanStillUpdate(){Organization org=organization();Producer row=new Producer(org,ProducerType.COMPANY,"Name",null,"123",null,null,null,null,null,null);id(row);ReflectionTestUtils.setField(row,"active",false);when(current.organizationId()).thenReturn(org.getId());when(producers.findByIdForUpdate(row.getId())).thenReturn(Optional.of(row));ProducerService service=new ProducerService(producers,organizations,current,audit);
        service.update(row.getId(),new UpdateProducerRequest(" Name ",null,null,null,null,null,null));verify(producers,never()).saveAndFlush(any());verifyNoInteractions(audit);
        service.update(row.getId(),new UpdateProducerRequest("Corrected",null,null,null,null,null,null));assertThat(row.isActive()).isFalse();assertThat(row.getTaxNumber()).isEqualTo("123");verify(audit).record(eq(org.getId()),isNull(),eq(AuditEntityType.PRODUCER),eq(row.getId()),eq(AuditAction.UPDATE),anyMap());
    }
    @Test void historyFreeProductUnitChangesButAnyOperationalHistoryBlocksAllMutationAndAudit(){Organization org=organization();Product row=new Product(org,"CODE","Name",null,UnitOfMeasure.KG);id(row);when(current.organizationId()).thenReturn(org.getId());when(products.findByIdForUpdate(row.getId())).thenReturn(Optional.of(row));when(products.saveAndFlush(row)).thenReturn(row);ProductService service=productService();
        service.update(row.getId(),new UpdateProductRequest("New name","Fruit",UnitOfMeasure.PIECE));assertThat(row.getDefaultUnit()).isEqualTo(UnitOfMeasure.PIECE);verify(audit).record(eq(org.getId()),isNull(),eq(AuditEntityType.PRODUCT),eq(row.getId()),eq(AuditAction.UPDATE),anyMap());
        clearInvocations(audit,products);when(products.findByIdForUpdate(row.getId())).thenReturn(Optional.of(row));when(transferItems.existsByProductId(row.getId())).thenReturn(true);
        assertThatThrownBy(()->service.update(row.getId(),new UpdateProductRequest("Rejected",null,UnitOfMeasure.BOX))).isInstanceOf(ProductUnitChangeConflictException.class);assertThat(row.getName()).isEqualTo("New name");verify(products,never()).saveAndFlush(any());verifyNoInteractions(audit);
    }
    @Test void updateEndpointsKeepMutationPolicyExact() throws Exception {assertPolicy(CustomerController.class,"update",UUID.class,UpdateCustomerRequest.class);assertPolicy(CustomerController.class,"updateRisk",UUID.class,com.halerp.backend.customer.api.dto.UpdateCustomerRiskRequest.class);assertPolicy(ProducerController.class,"update",UUID.class,UpdateProducerRequest.class);assertPolicy(ProductController.class,"update",UUID.class,UpdateProductRequest.class);}
    private ProductService productService(){return new ProductService(products,organizations,current,audit,receiptItems,saleItems,movements,lots,adjustments,transferItems,catalog);}
    private static void assertPolicy(Class<?> type,String name,Class<?>...args)throws Exception{Method method=type.getMethod(name,args);String policy=method.getAnnotation(PreAuthorize.class).value();assertThat(policy).contains("ORG_ADMIN","MANAGER").doesNotContain("SALES","RECEIVING","CASHIER");}
    private static Organization organization(){Organization org=new Organization("Org","ORG");id(org);return org;}
    private static void id(Object value){ReflectionTestUtils.setField(value,"id",UUID.randomUUID());}
}
