package com.halerp.backend.report.application;

import com.halerp.backend.auth.api.dto.LoginRequest;
import com.halerp.backend.auth.application.AuthService;
import com.halerp.backend.organization.persistence.OrganizationRepository;
import com.halerp.backend.platform.api.dto.*;
import com.halerp.backend.platform.application.*;
import com.halerp.backend.platform.domain.*;
import com.halerp.backend.platform.persistence.PlatformUserRepository;
import com.halerp.backend.product.domain.Product;
import com.halerp.backend.product.persistence.ProductRepository;
import com.halerp.backend.shared.domain.UnitOfMeasure;
import com.halerp.backend.shared.security.AuthenticatedUserPrincipal;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.*;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.*;

import java.math.BigDecimal;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Real PostgreSQL, MVC/Jackson and authenticated service calls AFTER fixture commits; no OSIV/test transaction. */
@SpringBootTest(properties={"spring.config.import=", "spring.jpa.open-in-view=false",
        "spring.datasource.hikari.connection-init-sql=SET TIME ZONE 'UTC'",
        "halerp.security.jwt.secret=report-date-synthetic-test-signing-material-only"})
class ReportBusinessDatePostgresTests {
    @Autowired Environment environment;
    @Autowired JdbcTemplate jdbc;
    @Autowired PlatformTransactionManager manager;
    @Autowired WebApplicationContext context;
    @Autowired PlatformUserRepository platformUsers;
    @Autowired PasswordEncoder passwords;
    @Autowired PlatformCatalogService catalog;
    @Autowired PlatformProvisioningService provisioning;
    @Autowired AuthService auth;
    @Autowired OrganizationRepository organizations;
    @Autowired ProductRepository products;
    @Autowired ObjectMapper json;
    MockMvc mvc;
    UUID org, branch, customer, producer, product;
    String token;

    @BeforeEach void committedFixture() throws Exception {
        assertThat(environment.getProperty("halerp.test-database.isolated", Boolean.class)).isTrue();
        assertThat(jdbc.queryForObject("select current_database()", String.class)).isEqualTo("halerp_test");
        assertThat(jdbc.queryForObject("show server_version", String.class)).startsWith("17.");
        assertThat(jdbc.queryForObject("show timezone", String.class)).isEqualTo("UTC");
        assertThat(environment.getProperty("spring.jpa.open-in-view", Boolean.class)).isFalse();
        mvc=MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        new TransactionTemplate(manager).executeWithoutResult(status->{
            String suffix=UUID.randomUUID().toString().substring(0,8), password="Synthetic-"+UUID.randomUUID()+"1!";
            var platform=platformUsers.saveAndFlush(new PlatformUser("date-platform-"+suffix,null,
                    passwords.encode(password),"Synthetic","Date"));
            SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                    AuthenticatedUserPrincipal.platform(platform.getId(),platform.getUsername()),null,
                    List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN"))));
            var pkg=catalog.create(new PlatformProductRequest("DATE-PKG-"+suffix,"Synthetic date package",null,null,1,0,true,null));
            catalog.addPrice(pkg.id(),new PlatformPriceRequest(BigDecimal.ONE,new BigDecimal("20"),"TRY",
                    LocalDate.now(PlatformCatalogService.BUSINESS_ZONE),null));
            catalog.changeStatus(pkg.id(),PlatformProductStatus.ACTIVE);
            var request=new PlatformProvisioningRequest("DATE-ORG-"+suffix,"Synthetic date organization","Synthetic company",
                    null,null,null,null,null,"MAIN","Main","Test city",null,null,null,
                    "date-admin-"+suffix,null,password,"Synthetic","Tester",pkg.id(),Instant.now().minusSeconds(60));
            var tenant=provisioning.provision(request);org=tenant.organizationId();branch=tenant.branchId();
            product=products.saveAndFlush(new Product(organizations.findById(org).orElseThrow(),"APPLE","Synthetic apple",null,UnitOfMeasure.KG)).getId();
            token=auth.login(new LoginRequest(request.organizationCode(),request.adminUsername(),password)).accessToken();
        });
        SecurityContextHolder.clearContext();
        assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
        customer=id(create("/api/organizations/"+org+"/customers",Map.of("customerType","COMPANY","name","Synthetic date customer")));
        producer=id(create("/api/organizations/"+org+"/producers",Map.of("producerType","INDIVIDUAL","name","Synthetic date producer")));
    }
    @AfterEach void clear(){SecurityContextHolder.clearContext();}

    @ParameterizedTest @ValueSource(strings={"2026-10-01","2026-01-01","2026-03-29","2026-10-25","2026-12-31"})
    void saleApiReportJsonCsvAndDateMembershipAgree(String date) throws Exception {
        var sale=create("/api/branches/"+branch+"/sales",Map.of("customerId",customer,"saleDate",date,
                "items",List.of(Map.of("productId",product,"quantity","1","unit","KG","unitPrice","1.25"))));
        UUID saleId=id(sale);
        assertThat(sale.path("saleDate").asText()).isEqualTo(date);
        assertThat(readJson("/api/sales/"+saleId).path("saleDate").asText()).isEqualTo(date);
        Map<String,Object> raw=jdbc.queryForMap("select sale_date,created_at,total_amount from sales where id=?",saleId);
        assertThat(raw.get("sale_date")).isInstanceOf(java.sql.Date.class);
        assertThat(((java.sql.Date)raw.get("sale_date")).toLocalDate()).isEqualTo(LocalDate.parse(date));
        assertThat(raw.get("created_at")).isInstanceOf(java.sql.Timestamp.class);
        String reportPath="/api/reports/sales?branchId="+branch+"&from="+date+"&to="+date;
        String reportBody=read(reportPath).andReturn().getResponse().getContentAsString();
        JsonNode report=json.readTree(reportBody), row=report.path("content").get(0);
        assertThat(report.path("totalElements").asLong()).isEqualTo(1);
        assertThat(row.path("saleId").asText()).isEqualTo(saleId.toString());
        assertThat(row.path("saleDate").asText()).isEqualTo(date);
        // A genuine report TIMESTAMP must preserve the same instant, including its time of day.
        assertThat(row.path("createdAt").asText())
                .isEqualTo(json.readTree(json.writeValueAsString(raw.get("created_at"))).asText());
        assertThat(Instant.parse(row.path("createdAt").asText()))
                .isEqualTo(((java.sql.Timestamp)raw.get("created_at")).toInstant().truncatedTo(java.time.temporal.ChronoUnit.MILLIS));
        assertThat(row.path("totalAmount").decimalValue()).isEqualByComparingTo("1.25");
        String before=LocalDate.parse(date).minusDays(1).toString();
        assertThat(readJson("/api/reports/sales?branchId="+branch+"&from="+before+"&to="+before).path("totalElements").asLong()).isZero();
        String csv=read("/api/reports/sales/export?branchId="+branch+"&from="+date+"&to="+date).andReturn().getResponse().getContentAsString();
        assertThat(csv).contains("\""+date+"\"").doesNotContain("T21:00:00");
        // Safe synthetic API output for the mounted renderer/PDF regression; no identity credentials.
        if(date.equals("2026-10-01")) {
            Path output=Path.of("target","report-date-evidence",ZoneId.systemDefault().getId().replace('/','-'));
            Files.createDirectories(output);Files.writeString(output.resolve("report.json"),reportBody);
            Files.writeString(output.resolve("report.csv"),csv);
        }
        System.out.println("RR19_DATE jvm="+ZoneId.systemDefault()+" db=UTC sale="+date+" report="+row.path("saleDate").asText()+" timestamp="+row.path("createdAt").asText());
    }

    @Test void receiptDateUsesTheSameCalendarContract() throws Exception {
        String date="2026-10-01";
        create("/api/branches/"+branch+"/goods-receipts",Map.of("producerId",producer,"receiptDate",date,
                "items",List.of(Map.of("productId",product,"quantity","2","unit","KG","unitCost","1.25"))));
        assertThat(readJson("/api/reports/goods-receipts?branchId="+branch+"&from="+date+"&to="+date)
                .path("content").get(0).path("receiptDate").asText()).isEqualTo(date);
    }

    @Test void financialRiskAndProfitabilitySiblingDatesStayCalendarDates() throws Exception {
        String date="2026-10-01";
        var receipt=create("/api/branches/"+branch+"/goods-receipts",Map.of("producerId",producer,"receiptDate",date,
                "items",List.of(Map.of("productId",product,"quantity","100","unit","KG","unitCost","1.25"))));
        action("/api/goods-receipts/"+id(receipt)+"/complete");
        var sale=create("/api/branches/"+branch+"/sales",Map.of("customerId",customer,"saleDate",date,
                "items",List.of(Map.of("productId",product,"quantity","1","unit","KG","unitPrice","2.00"))));
        action("/api/sales/"+id(sale)+"/complete");
        for (String kind : List.of("sales", "goods-receipts")) {
            String query = "?branchId="+branch+"&from="+date+"&to="+date;
            assertThat(readJson("/api/reports/"+kind+query).path("content").get(0).path("status").asText()).isEqualTo("COMPLETED");
            assertThat(read("/api/reports/"+kind+"/export"+query).andReturn().getResponse().getContentAsString())
                    .contains("Tamamlandı").doesNotContain("COMPLETED");
        }
        assertThat(readJson("/api/reports/profitability/sales?branchId="+branch+"&from="+date+"&to="+date)
                .path("content").get(0).path("saleDate").asText()).isEqualTo(date);
        var account=create("/api/treasury/accounts",Map.of("name","Synthetic cash","accountType","CASH","branchId",branch));
        create("/api/customers/"+customer+"/collections",Map.of("branchId",branch,"treasuryAccountId",id(account),
                "amount","100.00","collectionDate",date,"paymentMethod","CASH"));
        create("/api/producers/"+producer+"/payments",Map.of("branchId",branch,"treasuryAccountId",id(account),
                "amount","10.00","paymentDate",date,"paymentMethod","CASH"));
        for(String path:List.of("customer-collections","producer-payments")) {
            assertThat(readJson("/api/reports/"+path+"?branchId="+branch+"&from="+date+"&to="+date)
                    .path("content").get(0).path("transactionDate").asText()).isEqualTo(date);
            assertThat(readJson("/api/reports/"+path+"?branchId="+branch).path("content").get(0).path("paymentMethod").asText()).isEqualTo("CASH");
            assertThat(read("/api/reports/"+path+"/export?branchId="+branch).andReturn().getResponse().getContentAsString())
                    .contains("Tamamlandı", "Nakit").doesNotContain("COMPLETED", "CASH");
        }
        assertThat(read("/api/reports/customer-risk/export").andReturn().getResponse().getContentAsString())
                .contains("Normal").doesNotContain("NORMAL");
        mvc.perform(put("/api/customers/"+customer+"/risk").header("Authorization","Bearer "+token)
                .contentType("application/json").content(json.writeValueAsBytes(Map.of("status","WARNING",
                        "reason","Synthetic date evidence","validFrom",date,"validTo","2026-12-31"))))
                .andExpect(status().isOk());
        JsonNode risk=readJson("/api/reports/customer-risk").path("content").get(0);
        assertThat(risk.path("validFrom").asText()).isEqualTo(date);
        assertThat(risk.path("validTo").asText()).isEqualTo("2026-12-31");
        assertThat(read("/api/reports/customer-risk/export").andReturn().getResponse().getContentAsString())
                .contains("Uyarı", "2026-10-01", "2026-12-31").doesNotContain("WARNING");
    }

    private void action(String path)throws Exception {
        mvc.perform(post(path).header("Authorization","Bearer "+token)).andExpect(status().isOk());
    }

    private JsonNode create(String path,Map<String,Object> body)throws Exception {
        return json.readTree(mvc.perform(post(path).header("Authorization","Bearer "+token)
                .contentType("application/json").content(json.writeValueAsBytes(body)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsByteArray());
    }
    private ResultActions read(String path)throws Exception {
        assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
        return mvc.perform(get(path).header("Authorization","Bearer "+token)).andExpect(status().isOk());
    }
    private JsonNode readJson(String path)throws Exception{return json.readTree(read(path).andReturn().getResponse().getContentAsByteArray());}
    private static UUID id(JsonNode node){return UUID.fromString(node.path("id").asText());}
}
