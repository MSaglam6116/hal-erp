package com.halerp.backend.releasereadiness;

import com.halerp.backend.auth.api.dto.*;
import com.halerp.backend.auth.application.AuthService;
import com.halerp.backend.customer.domain.*;
import com.halerp.backend.customer.persistence.CustomerRepository;
import com.halerp.backend.hks.application.*;
import com.halerp.backend.hks.domain.*;
import com.halerp.backend.hks.integration.contract.HksOperation;
import com.halerp.backend.hks.integration.soap.*;
import com.halerp.backend.hks.persistence.*;
import com.halerp.backend.onboarding.application.*;
import com.halerp.backend.onboarding.domain.*;
import com.halerp.backend.onboarding.persistence.ImportRowRepository;
import com.halerp.backend.organization.domain.*;
import com.halerp.backend.organization.persistence.*;
import com.halerp.backend.product.domain.Product;
import com.halerp.backend.product.persistence.ProductRepository;
import com.halerp.backend.report.application.ProfitabilityReportService;
import com.halerp.backend.sale.api.dto.*;
import com.halerp.backend.sale.application.SaleService;
import com.halerp.backend.shared.domain.UnitOfMeasure;
import com.halerp.backend.shared.security.*;
import com.halerp.backend.user.api.dto.UpdateUserAccessRequest;
import com.halerp.backend.user.application.UserService;
import com.halerp.backend.user.domain.*;
import com.halerp.backend.user.persistence.AppUserRepository;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.*;
import static org.awaitility.Awaitility.await;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Committed service transactions in guardrail-owned disposable PostgreSQL; no ambient test transaction. */
@SpringBootTest(properties={"spring.config.import=","halerp.security.jwt.secret=wave-one-synthetic-test-signing-material-only-2026"})
class Wave1SecurityImportHksPostgresTests {
    private static final String OLD="Previous-Password-1!", NEW="New-Password-2!";
    @Autowired Environment environment;
    @Autowired JdbcTemplate jdbc;
    @Autowired PlatformTransactionManager manager;
    @Autowired OrganizationRepository organizations;
    @Autowired CompanyRepository companies;
    @Autowired BranchRepository branches;
    @Autowired AppUserRepository users;
    @Autowired PasswordEncoder passwords;
    @Autowired AuthService auth;
    @Autowired UserService userService;
    @Autowired JwtTokenService tokens;
    @Autowired WebApplicationContext context;
    @Autowired ProductRepository products;
    @Autowired CustomerRepository customers;
    @Autowired ImportBatchService imports;
    @Autowired ImportCoordinator coordinator;
    @Autowired ImportRowRepository rows;
    @Autowired SaleService sales;
    @Autowired ProfitabilityReportService profitability;
    @Autowired HksAccountRepository accounts;
    @Autowired HksWorkplaceMappingRepository mappings;
    @Autowired HksReferenceService references;
    @Autowired HksWorkplaceVerificationService verification;
    @MockitoBean HksReadOnlySoapClient client;
    private TransactionTemplate transactions;

    @BeforeEach void isolated(){
        assertThat(environment.getProperty("halerp.test-database.isolated",Boolean.class)).isTrue();
        assertThat(Arrays.asList(environment.getActiveProfiles())).contains("test");
        assertThat(jdbc.queryForObject("select current_database()",String.class)).isEqualTo("halerp_test");
        transactions=new TransactionTemplate(manager);
    }
    @AfterEach void clear(){SecurityContextHolder.clearContext();}
    record Fixture(Organization org,Company company,Branch branch,AppUser admin,AppUser operator){}
    private Fixture fixture(){return transactions.execute(s->{
        String suffix=UUID.randomUUID().toString();
        var org=organizations.saveAndFlush(new Organization("Synthetic Wave One","W1-"+suffix));
        var company=companies.saveAndFlush(new Company(org,"Synthetic company",null,null,null,null,null));
        var branch=branches.saveAndFlush(new Branch(company,"Synthetic branch","MAIN","Synthetic city",null,null,null));
        var admin=users.saveAndFlush(new AppUser(org,"admin-"+suffix,null,passwords.encode(OLD),"Synthetic","Admin",Set.of(UserRole.ORG_ADMIN)));
        var operator=users.saveAndFlush(new AppUser(org,"user-"+suffix,null,passwords.encode(OLD),"Synthetic","Operator",Set.of(UserRole.SALES)));
        return new Fixture(org,company,branch,admin,operator);
    });}
    private static void identity(AppUser user,UUID org){
        var principal=new AuthenticatedUserPrincipal(user.getId(),org,user.getUsername(),Set.copyOf(user.getRoles()));
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(principal,null,Set.of()));
    }
    private static void signal(CountDownLatch latch){try{assertThat(latch.await(15,TimeUnit.SECONDS)).isTrue();}catch(InterruptedException e){Thread.currentThread().interrupt();throw new AssertionError(e);}}

    @Test void deactivationCommitCannotBeOverwrittenAndHttpRejectsDisabledUser() throws Exception {
        Fixture f=race(false);
        SecurityContextHolder.clearContext();
        MockMvc mvc=MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        mvc.perform(post("/api/auth/login").contentType("application/json").content("{\"organizationCode\":\""+f.org().getCode()+"\",\"username\":\""+f.operator().getUsername()+"\",\"password\":\""+NEW+"\"}")).andExpect(status().isUnauthorized());
        // Original version and a token with the current version must both fail for a disabled user.
        mvc.perform(get("/api/auth/me").header("Authorization","Bearer "+tokens.issue(f.operator()).value())).andExpect(status().isUnauthorized());
        String currentToken=transactions.execute(s->tokens.issue(users.findById(f.operator().getId()).orElseThrow()).value());
        mvc.perform(get("/api/auth/me").header("Authorization","Bearer "+currentToken)).andExpect(status().isUnauthorized());
    }
    @Test void accessChangeCommitPreservesNewRolesAndBothVersionIncrements() throws Exception {race(true);}

    private Fixture race(boolean access) throws Exception {
        Fixture f=fixture();CountDownLatch adminReady=new CountDownLatch(1),commitAdmin=new CountDownLatch(1),passwordReady=new CountDownLatch(1);
        AtomicInteger adminPid=new AtomicInteger(),passwordPid=new AtomicInteger();
        try(var workers=Executors.newFixedThreadPool(2)){
            var administrative=workers.submit(()->{identity(f.admin(),f.org().getId());try{transactions.executeWithoutResult(s->{
                adminPid.set(jdbc.queryForObject("select pg_backend_pid()",Integer.class));
                if(access)userService.updateAccess(f.operator().getId(),new UpdateUserAccessRequest(Set.of(UserRole.MANAGER),Set.of()));
                else userService.updateActive(f.operator().getId(),false);
                adminReady.countDown();signal(commitAdmin);
            });}finally{SecurityContextHolder.clearContext();}});
            signal(adminReady);
            var changing=workers.submit(()->{identity(f.operator(),f.org().getId());try{transactions.executeWithoutResult(s->{
                passwordPid.set(jdbc.queryForObject("select pg_backend_pid()",Integer.class));passwordReady.countDown();
                auth.changePassword(new ChangePasswordRequest(OLD,NEW));
            });}finally{SecurityContextHolder.clearContext();}});
            signal(passwordReady);
            try{
                assertThat(passwordPid.get()).isNotEqualTo(adminPid.get());
                await().atMost(Duration.ofSeconds(10)).until(()->jdbc.queryForObject("select cardinality(pg_blocking_pids(?))>0",Boolean.class,passwordPid.get()));
            }finally{commitAdmin.countDown();}
            administrative.get(20,TimeUnit.SECONDS);changing.get(20,TimeUnit.SECONDS);
        }finally{commitAdmin.countDown();}
        transactions.executeWithoutResult(s->{var state=users.findById(f.operator().getId()).orElseThrow();
            assertThat(state.isActive()).isEqualTo(access);assertThat(state.getSecurityVersion()).isEqualTo(2);
            assertThat(state.getRoles()).containsExactly(access?UserRole.MANAGER:UserRole.SALES);
            assertThat(passwords.matches(NEW,state.getPasswordHash())).isTrue();
        });return f;
    }

    @Test void actualOpeningImportRetainsCostsAndProfitabilityConsumesThem(){
        Fixture f=fixture();identity(f.admin(),f.org().getId());
        Product product=products.saveAndFlush(new Product(f.org(),"SYNTHETIC","Synthetic product",null,UnitOfMeasure.KG));
        String csv="branch_code;product_code;quantity;unit;unit_cost;reason\nMAIN;SYNTHETIC;1000;KG;1.2345;Synthetic opening\n";
        var batch=imports.upload(ImportType.OPENING_INVENTORY,LocalDate.of(2026,10,1),new MockMultipartFile("file","synthetic.csv","text/csv",csv.getBytes(StandardCharsets.UTF_8)));
        transactions.executeWithoutResult(s->assertThat(rows.findAll().stream().filter(r->r.getBatch().getId().equals(batch.id())).findFirst().orElseThrow().getNormalizedData().get("unit_cost")).isEqualTo("1.2345"));
        assertThat(coordinator.confirm(batch.id()).status()).isEqualTo(ImportBatchStatus.COMPLETED);
        assertThat(jdbc.queryForObject("select unit_cost from opening_inventory_records where organization_id=?",BigDecimal.class,f.org().getId())).isEqualByComparingTo("1.2345");
        assertThat(jdbc.queryForObject("select opening_unit_cost from lots where organization_id=?",BigDecimal.class,f.org().getId())).isEqualByComparingTo("1.2345");
        assertThat(jdbc.queryForObject("select quantity from opening_inventory_records where organization_id=?",BigDecimal.class,f.org().getId())).isEqualByComparingTo("1000.000");
        assertThat(jdbc.queryForObject("select quantity*unit_cost from opening_inventory_records where organization_id=?",BigDecimal.class,f.org().getId())).isEqualByComparingTo("1234.5000");
        Customer customer=customers.saveAndFlush(new Customer(f.org(),CustomerType.COMPANY,"Synthetic customer",null,"1234567890",null,null,null,null,null,null));
        var sale=sales.create(f.branch().getId(),new CreateSaleRequest(customer.getId(),LocalDate.of(2026,10,2),null,List.of(new CreateSaleItemRequest(product.getId(),new BigDecimal("1000"),UnitOfMeasure.KG,new BigDecimal("2"),null)),Set.of()));
        sales.complete(sale.id());
        Map<String,Object> filters=new HashMap<>();for(String key:List.of("branchId","fromDate","toDate","customerId","productId","saleNumber","costComplete"))filters.put(key,null);
        var summary=profitability.sales(filters,0,20).summary();
        assertThat((BigDecimal)summary.get("knownCost")).isEqualByComparingTo("1234.50");
        assertThat((BigDecimal)summary.get("grossProfit")).isEqualByComparingTo("765.50");
    }
    private HksAccount account(Fixture f){return accounts.saveAndFlush(new HksAccount(f.org(),"Synthetic account",null,new EncryptedHksCredentials(new byte[17],new byte[12],(short)1,1),Instant.now()));}
    private static HksSoapResponse parsed(HksOperation operation,int limit,String collection,String rows){
        String xml="<s:Envelope xmlns:s='http://schemas.xmlsoap.org/soap/envelope/' xmlns:w='http://www.gtb.gov.tr//WebServices'><s:Body><w:"+operation.responseWrapper()+"><w:Sonuc><"+collection+">"+rows+"</"+collection+"></w:Sonuc></w:"+operation.responseWrapper()+"></s:Body></s:Envelope>";
        return new HksSoapResponseParser(limit).parse(operation,xml.getBytes(StandardCharsets.UTF_8),Duration.ZERO);
    }
    @Test void truncatedReferenceSyncCommitsStaleStateWithoutChangingHistoricalObservations(){
        Fixture f=fixture();identity(f.admin(),f.org().getId());var account=account(f);
        String initial="<Il><Id>1</Id><IlAdi>One</IlAdi></Il><Il><Id>2</Id><IlAdi>Two</IlAdi></Il>";
        when(client.invoke(any(),any())).thenReturn(parsed(HksOperation.ILLER,100,"Iller",initial));
        assertThat(references.sync(account.getId(),"ILLER",Map.of()).status()).isEqualTo(HksReferenceSyncStatus.FRESH);
        var before=jdbc.queryForList("select external_id,currently_observed,content_hash,last_seen_at from hks_reference_entries where account_id=? order by external_id",account.getId());
        String changed="<Il><Id>1</Id><IlAdi>Changed</IlAdi></Il><Il><Id>2</Id><IlAdi>Two</IlAdi></Il>";
        when(client.invoke(any(),any())).thenReturn(parsed(HksOperation.ILLER,1,"Iller",changed));
        var result=references.sync(account.getId(),"ILLER",Map.of());
        assertThat(result.status()).isEqualTo(HksReferenceSyncStatus.STALE);assertThat(result.lastRemoteErrorCode()).isEqualTo("TRUNCATED_RESULT");
        assertThat(jdbc.queryForList("select external_id,currently_observed,content_hash,last_seen_at from hks_reference_entries where account_id=? order by external_id",account.getId())).isEqualTo(before);
        assertThat(result.cachedEntryCount()).isEqualTo(2);
    }
    @Test void truncatedWorkplaceVerificationCannotCommitAbsenceThenCompleteResponseWorks(){
        Fixture f=fixture();identity(f.admin(),f.org().getId());var account=account(f);
        var mapping=transactions.execute(s->mappings.saveAndFlush(new HksWorkplaceMapping(f.org(),account,f.branch(),"DEPO","2","Two")));
        String entries="<Depo><Id>1</Id><DepoAdi>One</DepoAdi></Depo><Depo><Id>2</Id><DepoAdi>Two</DepoAdi></Depo>";
        when(client.invoke(any(),any())).thenReturn(parsed(HksOperation.DEPOLAR,1,"Depolar",entries));
        assertThatThrownBy(()->verification.verify(mapping.getId(),"synthetic")).isInstanceOf(HksIntegrationException.class);
        assertThat(jdbc.queryForObject("select remote_verification_status from hks_workplace_mappings where id=?",String.class,mapping.getId())).isEqualTo("NOT_CHECKED");
        assertThat(jdbc.queryForObject("select last_remote_verified_at is null from hks_workplace_mappings where id=?",Boolean.class,mapping.getId())).isTrue();
        when(client.invoke(any(),any())).thenReturn(parsed(HksOperation.DEPOLAR,100,"Depolar",entries));
        assertThat(verification.verify(mapping.getId(),"synthetic").remoteVerificationStatus()).isEqualTo(HksRemoteVerificationStatus.OBSERVED);
    }
}
