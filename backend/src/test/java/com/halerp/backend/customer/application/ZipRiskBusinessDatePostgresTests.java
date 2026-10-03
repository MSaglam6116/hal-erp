package com.halerp.backend.customer.application;

import com.halerp.backend.customer.api.dto.UpdateCustomerRiskRequest;
import com.halerp.backend.customer.domain.*;
import com.halerp.backend.customer.persistence.CustomerRepository;
import com.halerp.backend.operational.application.OperationalNotificationService;
import com.halerp.backend.organization.domain.*;
import com.halerp.backend.organization.persistence.*;
import com.halerp.backend.product.domain.Product;
import com.halerp.backend.product.persistence.ProductRepository;
import com.halerp.backend.report.application.AdvancedReportService;
import com.halerp.backend.sale.application.SaleService;
import com.halerp.backend.sale.api.dto.*;
import com.halerp.backend.shared.domain.UnitOfMeasure;
import com.halerp.backend.shared.security.AuthenticatedUserPrincipal;
import com.halerp.backend.user.domain.*;
import com.halerp.backend.user.persistence.AppUserRepository;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringBootTest(properties={"spring.config.import=", "spring.jpa.open-in-view=false", "spring.datasource.hikari.connection-init-sql=SET TIME ZONE 'UTC'"})
class ZipRiskBusinessDatePostgresTests {
    @Autowired OrganizationRepository organizations;
    @Autowired CompanyRepository companies;
    @Autowired BranchRepository branches;
    @Autowired CustomerRepository customers;
    @Autowired ProductRepository products;
    @Autowired AppUserRepository users;
    @Autowired CustomerRiskService risk;
    @Autowired CustomerService customerService;
    @Autowired CustomerRiskBusinessDate businessDate;
    @Autowired AdvancedReportService reports;
    @Autowired OperationalNotificationService notifications;
    @Autowired SaleService sales;
    @Autowired TransactionTemplate transactions;
    @Autowired JdbcTemplate jdbc;
    @MockitoBean Clock clock;
    UUID org, actor, customer, branch, product;

    @BeforeEach void fixture() {
        assertThat(jdbc.queryForObject("show server_version", String.class)).startsWith("17.");
        assertThat(jdbc.queryForObject("show timezone", String.class)).isEqualTo("UTC");
        assertThat(jdbc.queryForObject("select current_database()", String.class)).isEqualTo("halerp_test");
        transactions.executeWithoutResult(s -> {
            var organization = organizations.saveAndFlush(new Organization("ZIP risk synthetic", "ZIP-RISK-" + UUID.randomUUID())); org=organization.getId();
            var company = companies.saveAndFlush(new Company(organization,"Synthetic",null,null,null,null,null));
            branch=branches.saveAndFlush(new Branch(company,"Synthetic","MAIN","Test city",null,null,null)).getId();
            customer=customers.saveAndFlush(new Customer(organization,CustomerType.COMPANY,"Synthetic risk",null,null,null,null,null,null,null,null)).getId();
            product=products.saveAndFlush(new Product(organization,"ZIP","Synthetic",null,UnitOfMeasure.KG)).getId();
            actor=users.saveAndFlush(new AppUser(organization,"zip-"+org,null,"unused-synthetic","ZIP","Tester",Set.of(UserRole.ORG_ADMIN))).getId();
        });
        var principal=new AuthenticatedUserPrincipal(actor,org,"zip-"+org,Set.of(UserRole.ORG_ADMIN));
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(principal,null,List.of()));
        at("2026-10-03T21:30:00Z");
    }
    @AfterEach void clear(){SecurityContextHolder.clearContext();}
    private void at(String instant) {
        Clock fixed=Clock.fixed(Instant.parse(instant),ZoneOffset.UTC);
        when(clock.instant()).thenReturn(fixed.instant()); when(clock.getZone()).thenReturn(ZoneOffset.UTC);
        when(clock.withZone(any(ZoneId.class))).thenAnswer(i -> fixed.withZone(i.getArgument(0)));
    }
    private void profile(LocalDate from,LocalDate to) { risk.update(customer,new UpdateCustomerRiskRequest(CustomerRiskStatus.BLOCKED,"Synthetic risk",from,to)); }
    private CreateSaleRequest sale(LocalDate date) { return new CreateSaleRequest(customer,date,null,List.of(new CreateSaleItemRequest(product,BigDecimal.ONE,UnitOfMeasure.KG,BigDecimal.TEN,null)),Set.of()); }
    private void surfaces(boolean effective, boolean expired) {
        LocalDate date=businessDate.today();
        var response=risk.responses(List.of(customer)).get(customer);
        assertThat(response.effectiveStatus()).isEqualTo(effective?CustomerRiskStatus.BLOCKED:CustomerRiskStatus.NORMAL); assertThat(response.expired()).isEqualTo(expired);
        assertThat(customerService.findById(customer).risk()).isEqualTo(response);
        Map<String,Object> params=new HashMap<>();params.put("branchId",null);params.put("search",null);params.put("configuredStatus",null);params.put("effectiveStatus",null);
        // Even a supplied internal map cannot override the authoritative business date.
        params.put("businessDate",LocalDate.of(1900,1,1));
        var report=reports.risk(params,0,25);assertThat(report.totalElements()).isEqualTo(1);
        var row=report.content().getFirst(); assertThat(row.get("effectiveStatus")).isEqualTo(effective?"BLOCKED":"NORMAL"); assertThat(row.get("expired")).isEqualTo(expired);
        assertThat(report.summary().get("blockedCount")).isEqualTo(effective?1L:0L);
        var feed=notifications.list(null,null,0,1);assertThat(feed.totalElements()).isEqualTo(effective?1:0);
        if(effective)assertThat(feed.content().getFirst().sourceId()).isEqualTo(customer);else assertThat(feed.content()).isEmpty();
        if(effective) {
            assertThatThrownBy(() -> transactions.executeWithoutResult(s -> risk.requireSaleAllowed(customers.findById(customer).orElseThrow(),date))).isInstanceOf(CustomerRiskBlockedException.class);
            assertThatThrownBy(() -> sales.create(branch,sale(date))).isInstanceOf(CustomerRiskBlockedException.class);
        } else {
            assertThatCode(() -> transactions.executeWithoutResult(s -> risk.requireSaleAllowed(customers.findById(customer).orElseThrow(),date))).doesNotThrowAnyException();
            assertThat(sales.create(branch,sale(date)).customerId()).isEqualTo(customer);
        }
        System.out.println("ZIP_RISK jvm="+ZoneId.systemDefault()+" db=UTC businessDate="+date+" effective="+response.effectiveStatus()+" report="+row.get("effectiveStatus")+" notifications="+feed.totalElements()+" expired="+expired);
    }
    @ParameterizedTest @ValueSource(strings={"Europe/Istanbul","UTC"})
    void midnightBoundaryAgreesAcrossAllSurfacesRegardlessOfSystemZone(String systemZone) {
        TimeZone original=TimeZone.getDefault();
        try {
            TimeZone.setDefault(TimeZone.getTimeZone(systemZone));
            at("2026-10-03T20:30:00Z");profile(LocalDate.of(2026,10,4),null);
            assertThat(businessDate.today()).isEqualTo(LocalDate.of(2026,10,3)); surfaces(false,false);
            UUID draft=sales.create(branch,sale(LocalDate.of(2026,10,3))).id();
            at("2026-10-03T21:30:00Z");assertThat(businessDate.today()).isEqualTo(LocalDate.of(2026,10,4));surfaces(true,false);
            assertThatThrownBy(() -> sales.complete(draft)).isInstanceOf(CustomerRiskBlockedException.class);
            // Reproduce the former clock disagreement at the fixed instant on real PostgreSQL.
            assertThat(jdbc.queryForObject("select (cast(? as timestamptz) at time zone 'UTC')::date",LocalDate.class,"2026-10-03T21:30:00Z")).isEqualTo(LocalDate.of(2026,10,3));
            assertThat(jdbc.queryForObject("select (cast(? as timestamptz) at time zone 'Europe/Istanbul')::date",LocalDate.class,"2026-10-03T21:30:00Z")).isEqualTo(LocalDate.of(2026,10,4));
        } finally {TimeZone.setDefault(original);}
    }
    @Test void validToIsInclusive(){profile(LocalDate.of(2026,10,4),LocalDate.of(2026,10,4));surfaces(true,false);}
    @Test void previousValidToIsExpired(){profile(LocalDate.of(2026,10,1),LocalDate.of(2026,10,3));surfaces(false,true);}
    @Test void noValidToRemainsOpenEnded(){profile(LocalDate.of(2026,10,1),null);surfaces(true,false);}
    @Test void futureValidFromRemainsIneffective(){profile(LocalDate.of(2026,10,5),null);surfaces(false,false);}
}
