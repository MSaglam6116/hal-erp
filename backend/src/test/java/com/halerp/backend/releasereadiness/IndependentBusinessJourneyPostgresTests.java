package com.halerp.backend.releasereadiness;

import com.halerp.backend.customer.api.dto.CreateCustomerRequest;
import com.halerp.backend.customer.application.CustomerService;
import com.halerp.backend.customer.domain.CustomerType;
import com.halerp.backend.producer.api.dto.CreateProducerRequest;
import com.halerp.backend.producer.application.ProducerService;
import com.halerp.backend.producer.domain.ProducerType;
import com.halerp.backend.product.api.dto.CreateProductRequest;
import com.halerp.backend.product.application.ProductService;
import com.halerp.backend.receiving.api.dto.*;
import com.halerp.backend.receiving.application.GoodsReceiptService;
import com.halerp.backend.sale.api.dto.*;
import com.halerp.backend.sale.application.*;
import com.halerp.backend.financial.api.dto.*;
import com.halerp.backend.financial.application.FinancialTransactionService;
import com.halerp.backend.financial.domain.PaymentMethod;
import com.halerp.backend.treasury.api.dto.CreateTreasuryAccountRequest;
import com.halerp.backend.treasury.application.TreasuryAccountService;
import com.halerp.backend.treasury.domain.TreasuryAccountType;
import com.halerp.backend.report.application.OperationalReportService;
import com.halerp.backend.shared.domain.UnitOfMeasure;
import com.halerp.backend.shared.security.AuthenticatedUserPrincipal;
import com.halerp.backend.user.domain.UserRole;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Supplier;
import static org.assertj.core.api.Assertions.*;

/** Committed synthetic journeys and authoritative final-state assertions on guard-owned PostgreSQL only. */
@SpringBootTest(properties={"spring.config.import=", "spring.jpa.open-in-view=false"})
class IndependentBusinessJourneyPostgresTests {
    @Autowired Environment environment;
    @Autowired JdbcTemplate jdbc;
    @Autowired PlatformTransactionManager manager;
    @Autowired CustomerService customers;
    @Autowired ProducerService producers;
    @Autowired ProductService products;
    @Autowired GoodsReceiptService receipts;
    @Autowired SaleService sales;
    @Autowired TreasuryAccountService treasury;
    @Autowired FinancialTransactionService finance;
    @Autowired OperationalReportService reports;
    final LocalDate date=LocalDate.of(2026,10,5);
    record Fixture(UUID org,UUID actor,UUID branch,UUID customer,UUID producer,UUID product) {}

    Fixture fixture() {
        assertThat(environment.getProperty("halerp.test-database.isolated",Boolean.class)).isTrue();
        assertThat(environment.getProperty("halerp.hks.transport.enabled",Boolean.class)).isFalse();
        assertThat(environment.getProperty("halerp.einvoice.transport.enabled",Boolean.class)).isFalse();
        UUID org=UUID.randomUUID(), actor=UUID.randomUUID(),branch=UUID.randomUUID(),company=UUID.randomUUID();
        Fixture shell=new Fixture(org,actor,branch,null,null,null);
        return transaction(shell,()->{
            jdbc.update("insert into organizations(id,name,code,active,created_at,updated_at) values(?,'Independent synthetic audit',?,true,now(),now())",org,"IA-"+org);
            jdbc.update("insert into companies(id,organization_id,name,active,created_at,updated_at) values(?,?,'Synthetic company',true,now(),now())",company,org);
            jdbc.update("insert into branches(id,company_id,name,code,city,active,created_at,updated_at) values(?,?,'Synthetic branch','MAIN','Synthetic city',true,now(),now())",branch,company);
            jdbc.update("insert into app_users(id,organization_id,username,password_hash,first_name,last_name,active,created_at,updated_at) values(?,?,'audit-actor','unused-synthetic-hash','Audit','Actor',true,now(),now())",actor,org);
            UUID customer=customers.create(org,new CreateCustomerRequest(CustomerType.COMPANY,"Synthetic buyer",null,null,null,null,null,null,null,null)).id();
            UUID producer=producers.create(org,new CreateProducerRequest(ProducerType.COMPANY,"Synthetic producer",null,null,null,null,null,null,null,null)).id();
            UUID product=products.create(org,new CreateProductRequest("SYNTHETIC","Synthetic product",null,null,null,UnitOfMeasure.KG,new BigDecimal("1.00"))).id();
            return new Fixture(org,actor,branch,customer,producer,product);
        });
    }
    <T>T transaction(Fixture f,Supplier<T> work) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(new AuthenticatedUserPrincipal(f.actor,f.org,"audit-actor",Set.of(UserRole.ORG_ADMIN)),null,List.of()));
        try{return new TransactionTemplate(manager).execute(status->work.get());}
        finally{SecurityContextHolder.clearContext();}
    }
    UUID receive(Fixture f,String quantity) {
        return transaction(f,()->{var result=receipts.create(f.branch,new CreateGoodsReceiptRequest(f.producer,date,null,List.of(new CreateGoodsReceiptItemRequest(f.product,new BigDecimal(quantity),UnitOfMeasure.KG,null,null,null,null,new BigDecimal("2.0000"),null)),Set.of()));receipts.complete(result.id());return result.id();});
    }
    UUID sale(Fixture f,String quantity,String price) {
        return transaction(f,()->sales.create(f.branch,new CreateSaleRequest(f.customer,date,null,List.of(new CreateSaleItemRequest(f.product,new BigDecimal(quantity),UnitOfMeasure.KG,new BigDecimal(price),null)),Set.of())).id());
    }
    BigDecimal stock(Fixture f){return jdbc.queryForObject("select coalesce(sum(quantity),0) from inventory_movements where organization_id=? and product_id=?",BigDecimal.class,f.org,f.product);}
    BigDecimal balance(Fixture f,String partyType){return jdbc.queryForObject("select coalesce(sum(m.amount),0) from financial_movements m join financial_accounts a on a.id=m.financial_account_id where m.organization_id=? and a.party_type=?",BigDecimal.class,f.org,partyType);}

    @Test void receiptSaleCollectionPaymentReportsAndCancellationsReconcileAfterCommit() {
        Fixture f=fixture();UUID receipt=receive(f,"100.000"),sale=sale(f,"25.000","5.0000");
        transaction(f,()->sales.complete(sale));
        UUID cash=transaction(f,()->treasury.create(new CreateTreasuryAccountRequest("AUDIT-CASH","Synthetic cash",TreasuryAccountType.CASH,f.branch)).id());
        UUID collection=transaction(f,()->finance.createCollection(f.customer,new CreateCustomerCollectionRequest(f.branch,cash,new BigDecimal("80.00"),date,PaymentMethod.CASH,null,null)).id());
        UUID payment=transaction(f,()->finance.createPayment(f.producer,new CreateProducerPaymentRequest(f.branch,cash,new BigDecimal("50.00"),date,PaymentMethod.CASH,null,null)).id());
        assertThat(stock(f)).isEqualByComparingTo("75.000");
        assertThat(balance(f,"CUSTOMER")).isEqualByComparingTo("45.00");
        assertThat(balance(f,"PRODUCER")).isEqualByComparingTo("150.00");
        assertThat(jdbc.queryForObject("select sum(amount) from treasury_movements where treasury_account_id=?",BigDecimal.class,cash)).isEqualByComparingTo("30.00");
        var report=transaction(f,()->reports.summary(f.branch,date,date));
        assertThat(report.salesTotal()).isEqualByComparingTo("125.00");
        assertThat(report.producerPayableTotal()).isEqualByComparingTo("200.00");
        assertThat(report.collections()).isEqualByComparingTo("80.00");
        assertThat(report.producerPayments()).isEqualByComparingTo("50.00");
        assertThat(report.customerReceivables()).isEqualByComparingTo("45.00");
        assertThat(report.producerPayables()).isEqualByComparingTo("150.00");
        assertThat(jdbc.queryForObject("select count(*) from audit_events where organization_id=? and actor_user_id=? and entity_id in (?,?,?,?)",Integer.class,f.org,f.actor,receipt,sale,collection,payment)).isEqualTo(6);
        transaction(f,()->{sales.cancel(sale);finance.cancelPayment(payment);finance.cancelCollection(collection);return null;});
        assertThat(stock(f)).isEqualByComparingTo("100.000");assertThat(balance(f,"CUSTOMER")).isZero();assertThat(balance(f,"PRODUCER")).isEqualByComparingTo("200.00");
        assertThat(jdbc.queryForObject("select sum(amount) from treasury_movements where treasury_account_id=?",BigDecimal.class,cash)).isZero();
        assertThat(transaction(f,()->reports.summary(f.branch,date,date)).salesCount()).isZero();
        // Current policy rejects a receipt with any downstream movement, even after a sale return.
        assertThatThrownBy(()->transaction(f,()->receipts.reverse(receipt)))
                .isInstanceOf(com.halerp.backend.receiving.application.GoodsReceiptReversalConflictException.class);
        assertThat(stock(f)).isEqualByComparingTo("100.000");
        assertThat(balance(f,"PRODUCER")).isEqualByComparingTo("200.00");
    }

    @Test void unusedReceiptReversalReconcilesStockPayableAndReport() {
        Fixture f=fixture();UUID receipt=receive(f,"10.000");
        transaction(f,()->receipts.reverse(receipt));
        assertThat(stock(f)).isZero();assertThat(balance(f,"PRODUCER")).isZero();
        assertThat(transaction(f,()->reports.summary(f.branch,date,date)).producerPayableTotal()).isZero();
        assertThat(jdbc.queryForObject("select count(*) from audit_events where organization_id=? and entity_id=? and action='REVERSE'",Integer.class,f.org,receipt)).isEqualTo(1);
    }

    @Test void competingSalesCannotConsumeMoreThanAvailableStock() throws Exception {
        Fixture f=fixture();receive(f,"10.000");UUID a=sale(f,"7.000","10.0000"),b=sale(f,"7.000","10.0000");
        CountDownLatch ready=new CountDownLatch(2),go=new CountDownLatch(1);
        try(var pool=Executors.newFixedThreadPool(2)) {
            List<Future<Boolean>> outcomes=new ArrayList<>();
            for(UUID id:List.of(a,b))outcomes.add(pool.submit(()->{ready.countDown();assertThat(go.await(10,TimeUnit.SECONDS)).isTrue();try{transaction(f,()->sales.complete(id));return true;}catch(InsufficientStockException expected){return false;}}));
            assertThat(ready.await(10,TimeUnit.SECONDS)).isTrue();go.countDown();
            int completed=0;for(var outcome:outcomes)if(outcome.get(30,TimeUnit.SECONDS))completed++;
            assertThat(completed).isEqualTo(1);
        } finally{go.countDown();}
        assertThat(stock(f)).isEqualByComparingTo("3.000");
        assertThat(balance(f,"CUSTOMER")).isEqualByComparingTo("70.00");
        assertThat(jdbc.queryForObject("select count(*) from sales where organization_id=? and status='COMPLETED'",Integer.class,f.org)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from inventory_movements where organization_id=? and movement_type='SALE'",Integer.class,f.org)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from audit_events where organization_id=? and entity_type='SALE' and action='COMPLETE'",Integer.class,f.org)).isEqualTo(1);
    }
}
