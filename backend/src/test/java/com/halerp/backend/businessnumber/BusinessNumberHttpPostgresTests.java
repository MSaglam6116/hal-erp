package com.halerp.backend.businessnumber;

import com.halerp.backend.auth.api.dto.LoginRequest;
import com.halerp.backend.auth.application.AuthService;
import com.halerp.backend.organization.domain.*;
import com.halerp.backend.organization.persistence.*;
import com.halerp.backend.platform.api.dto.*;
import com.halerp.backend.platform.application.*;
import com.halerp.backend.platform.domain.*;
import com.halerp.backend.platform.persistence.PlatformUserRepository;
import com.halerp.backend.product.domain.Product;
import com.halerp.backend.product.persistence.ProductRepository;
import com.halerp.backend.shared.domain.UnitOfMeasure;
import com.halerp.backend.shared.security.AuthenticatedUserPrincipal;
import com.halerp.backend.treasury.domain.*;
import com.halerp.backend.treasury.persistence.TreasuryAccountRepository;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Real MVC/Jackson/security/JPA/PostgreSQL workflows; the outer test transaction rolls back every fixture. */
@SpringBootTest
@Transactional
class BusinessNumberHttpPostgresTests {
    @Autowired WebApplicationContext context;
    @Autowired FilterChainProxy security;
    @Autowired PlatformUserRepository platformUsers;
    @Autowired PasswordEncoder passwords;
    @Autowired PlatformCatalogService catalog;
    @Autowired PlatformProvisioningService provisioning;
    @Autowired AuthService auth;
    @Autowired OrganizationRepository organizations;
    @Autowired CompanyRepository companies;
    @Autowired BranchRepository branches;
    @Autowired ProductRepository products;
    @Autowired TreasuryAccountRepository accounts;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    private MockMvc mvc;
    private UUID org, branch, otherBranch, product, customer, producer, sourceAccount, destinationAccount;
    private String token;
    private final String today = LocalDate.now().toString();

    @BeforeEach void setup() throws Exception {
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(security).build();
        String suffix = UUID.randomUUID().toString().substring(0,8);
        String ephemeralPassword = "N"+UUID.randomUUID()+"a1";
        PlatformUser platform = platformUsers.saveAndFlush(new PlatformUser("numbering-platform-"+suffix, null,
                passwords.encode(ephemeralPassword), "Numbering", "Test"));
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                AuthenticatedUserPrincipal.platform(platform.getId(),platform.getUsername()),null,
                List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN"))));
        var pkg = catalog.create(new PlatformProductRequest("NUM-PKG-"+suffix,"Numbering test package",null,null,1,0,true,null));
        catalog.addPrice(pkg.id(),new PlatformPriceRequest(BigDecimal.ONE,new BigDecimal("20"),"TRY",
                LocalDate.now(PlatformCatalogService.BUSINESS_ZONE),null));
        catalog.changeStatus(pkg.id(),PlatformProductStatus.ACTIVE);
        var request = new PlatformProvisioningRequest("NUM-ORG-"+suffix,"Numbering test organization","Numbering company",
                null,null,null,null,null,"MAIN","Main","Test city",null,null,null,
                "numbering-admin-"+suffix,null,ephemeralPassword,"Numbering","Tester",pkg.id(),Instant.now().minusSeconds(60));
        var tenant = provisioning.provision(request);
        org=tenant.organizationId();branch=tenant.branchId();
        var organization=organizations.findById(org).orElseThrow();
        otherBranch=branches.saveAndFlush(new Branch(companies.findById(tenant.companyId()).orElseThrow(),"Second","SECOND","Test city",null,null,null)).getId();
        product=products.saveAndFlush(new Product(organization,"APPLE-A","Test product",null,UnitOfMeasure.KG)).getId();
        sourceAccount=accounts.saveAndFlush(new TreasuryAccount(organization,null,"MAIN-CASH","Main cash",TreasuryAccountType.CASH)).getId();
        destinationAccount=accounts.saveAndFlush(new TreasuryAccount(organization,null,"SECOND-CASH","Second cash",TreasuryAccountType.CASH)).getId();
        token=auth.login(new LoginRequest(request.organizationCode(),request.adminUsername(),ephemeralPassword)).accessToken();
        SecurityContextHolder.clearContext();
        customer=id(create("/api/organizations/"+org+"/customers",Map.of("customerType","COMPANY","name","Numbered customer")));
        producer=id(create("/api/organizations/"+org+"/producers",Map.of("producerType","COMPANY","name","Numbered producer")));
    }
    @AfterEach void clearSecurity(){SecurityContextHolder.clearContext();}

    @Test void externalReferencesAreAcceptedPersistedAndDistinctFromGeneratedCollectionAndPaymentNumbers() throws Exception {
        var collectionBody=collectionBody();
        collectionBody.put("referenceNumber","BANK-EXTERNAL-104");
        rejectPost("/api/customers/"+customer+"/collections",collectionBody,"businessNumber");
        var collection=create("/api/customers/"+customer+"/collections",collectionBody);
        assertThat(collection.path("businessNumber").asText()).isEqualTo("THS-000001");
        assertThat(collection.path("referenceNumber").asText()).isEqualTo("BANK-EXTERNAL-104");
        assertThat(jdbc.queryForObject("select reference_number from customer_collections where id=?",String.class,id(collection))).isEqualTo("BANK-EXTERNAL-104");

        var paymentBody=paymentBody();paymentBody.put("referenceNumber","DOCUMENT-EXTERNAL-17");
        rejectPost("/api/producers/"+producer+"/payments",paymentBody,"businessNumber");
        var payment=create("/api/producers/"+producer+"/payments",paymentBody);
        assertThat(payment.path("businessNumber").asText()).isEqualTo("ODM-000001");
        assertThat(jdbc.queryForObject("select reference_number from producer_payments where id=?",String.class,id(payment))).isEqualTo("DOCUMENT-EXTERNAL-17");
        for(String number:List.of("THS-000001","BANK-EXTERNAL-104")) {
            read("/api/reports/customer-collections?branchId="+branch+"&search="+number)
                    .andExpect(jsonPath("$.content[0].businessNumber").value("THS-000001"));
        }
        for(String number:List.of("ODM-000001","DOCUMENT-EXTERNAL-17")) {
            read("/api/reports/producer-payments?branchId="+branch+"&search="+number)
                    .andExpect(jsonPath("$.content[0].businessNumber").value("ODM-000001"));
        }
        read("/api/customers/"+customer+"/statement").andExpect(jsonPath("$.movements.content[0].businessReference").value("THS-000001"));
        read("/api/producers/"+producer+"/statement").andExpect(jsonPath("$.movements.content[0].businessReference").value("ODM-000001"));
        String collectionCsv=read("/api/reports/customer-collections/export?branchId="+branch).andReturn().getResponse().getContentAsString();
        String paymentCsv=read("/api/reports/producer-payments/export?branchId="+branch).andReturn().getResponse().getContentAsString();
        assertThat(collectionCsv).contains("Tahsilat No","THS-000001","BANK-EXTERNAL-104");
        assertThat(paymentCsv).contains("Ödeme No","ODM-000001","DOCUMENT-EXTERNAL-17");
        // Restore the spent cash first: cancelling a consumed collection must not bypass treasury balance guards.
        postAction("/api/producer-payments/"+id(payment)+"/cancel").andExpect(jsonPath("$.businessNumber").value("ODM-000001"));
        postAction("/api/collections/"+id(collection)+"/cancel").andExpect(jsonPath("$.businessNumber").value("THS-000001"));
        assertThat(create("/api/customers/"+customer+"/collections",collectionBody).path("businessNumber").asText()).isEqualTo("THS-000002");
    }

    @Test void generatedOperationalNumbersAreReturnedSearchableAndImmutableThroughRealHttpWorkflows() throws Exception {
        read("/api/organizations/"+org+"/customers/search?query=MUS-000001").andExpect(jsonPath("$[0].id").value(customer.toString()));
        read("/api/organizations/"+org+"/producers/search?query=URE-000001").andExpect(jsonPath("$[0].id").value(producer.toString()));
        rejectPut("/api/customers/"+customer,Map.of("name","Updated name"),"businessNumber");
        rejectPut("/api/producers/"+producer,Map.of("name","Updated name"),"businessNumber");

        var receiptBody=new LinkedHashMap<String,Object>(Map.of("producerId",producer,"receiptDate",today,"items",
                List.of(Map.of("productId",product,"quantity","100","unit","KG","unitCost","1"))));
        rejectPost("/api/branches/"+branch+"/goods-receipts",receiptBody,"receiptNumber");
        var receipt=create("/api/branches/"+branch+"/goods-receipts",receiptBody);
        assertThat(receipt.path("receiptNumber").asText()).isEqualTo("MKB-000001");
        rejectPut("/api/goods-receipts/"+id(receipt),receiptBody,"receiptNumber");
        update("/api/goods-receipts/"+id(receipt),receiptBody).andExpect(jsonPath("$.receiptNumber").value("MKB-000001"));
        postAction("/api/goods-receipts/"+id(receipt)+"/complete");
        read("/api/branches/"+branch+"/goods-receipts/search?receiptNumber=MKB-000001").andExpect(jsonPath("$.content[0].id").value(id(receipt).toString()));

        var saleBody=Map.<String,Object>of("customerId",customer,"saleDate",today,"items",List.of(Map.of("productId",product,"quantity","1","unit","KG","unitPrice","2")));
        rejectPost("/api/branches/"+branch+"/sales",saleBody,"saleNumber");
        var sale=create("/api/branches/"+branch+"/sales",saleBody);
        assertThat(sale.path("saleNumber").asText()).isEqualTo("STS-000001");
        rejectPut("/api/sales/"+id(sale),saleBody,"saleNumber");
        update("/api/sales/"+id(sale),saleBody).andExpect(jsonPath("$.saleNumber").value("STS-000001"));
        read("/api/branches/"+branch+"/sales/search?saleNumber=STS-000001").andExpect(jsonPath("$.content[0].id").value(id(sale).toString()));
        postAction("/api/sales/"+id(sale)+"/complete");
        read("/api/customers/"+customer+"/statement").andExpect(jsonPath("$.movements.content[0].businessReference").value("STS-000001"));

        var adjustmentBody=Map.<String,Object>of("productId",product,"type","ADJUSTMENT_IN","quantity","2","unit","KG","reason","Numbering test");
        rejectPost("/api/branches/"+branch+"/inventory-adjustments",adjustmentBody,"businessNumber");
        var adjustment=create("/api/branches/"+branch+"/inventory-adjustments",adjustmentBody);
        assertThat(adjustment.path("businessNumber").asText()).isEqualTo("SDZ-000001");
        read("/api/branches/"+branch+"/inventory-movements?search=SDZ-000001").andExpect(jsonPath("$.content[0].sourceNumber").value("SDZ-000001"));
        read("/api/branches/"+branch+"/inventory-movements?search=LOT-000001").andExpect(jsonPath("$.content[0].lotNumber").value("LOT-000001"));

        var transferBody=Map.<String,Object>of("sourceBranchId",branch,"destinationBranchId",otherBranch,"transferDate",today,
                "items",List.of(Map.of("productId",product,"quantity","1","unit","KG")));
        rejectPost("/api/stock-transfers",transferBody,"transferNumber");
        var transfer=create("/api/stock-transfers",transferBody);
        assertThat(transfer.path("transferNumber").asText()).isEqualTo("STR-000001");
        rejectPut("/api/stock-transfers/"+id(transfer),transferBody,"transferNumber");
        update("/api/stock-transfers/"+id(transfer),transferBody).andExpect(jsonPath("$.transferNumber").value("STR-000001"));
        postAction("/api/stock-transfers/"+id(transfer)+"/complete");
        read("/api/stock-transfers?branchId="+branch+"&transferNumber=STR-000001").andExpect(jsonPath("$.content[0].id").value(id(transfer).toString()));

        create("/api/customers/"+customer+"/collections",collectionBody());
        var treasuryBody=Map.<String,Object>of("sourceAccountId",sourceAccount,"destinationAccountId",destinationAccount,"amount","10","transferDate",today);
        rejectPost("/api/treasury/transfers",treasuryBody,"referenceNumber");
        var treasury=create("/api/treasury/transfers",treasuryBody);
        assertThat(treasury.path("referenceNumber").asText()).isEqualTo("KTR-000001");
        read("/api/treasury/transfers?search=KTR-000001").andExpect(jsonPath("$.content[0].id").value(id(treasury).toString()));
        read("/api/treasury/accounts/"+sourceAccount+"/statement").andExpect(jsonPath("$.movements.content[0].businessReference").value("KTR-000001"));
        mvc.perform(get("/api/platform/products").header("Authorization","Bearer "+token)).andExpect(status().isForbidden());
    }

    private Map<String,Object> collectionBody(){return new LinkedHashMap<>(Map.of("branchId",branch,"treasuryAccountId",sourceAccount,"amount","100","collectionDate",today,"paymentMethod","CASH"));}
    private Map<String,Object> paymentBody(){return new LinkedHashMap<>(Map.of("branchId",branch,"treasuryAccountId",sourceAccount,"amount","10","paymentDate",today,"paymentMethod","CASH"));}
    private JsonNode create(String path,Map<String,Object> body)throws Exception{return json.readTree(mvc.perform(post(path).header("Authorization","Bearer "+token).contentType("application/json").content(json.writeValueAsBytes(body))).andExpect(status().isCreated()).andReturn().getResponse().getContentAsByteArray());}
    private ResultActions update(String path,Map<String,Object> body)throws Exception{return mvc.perform(put(path).header("Authorization","Bearer "+token).contentType("application/json").content(json.writeValueAsBytes(body))).andExpect(status().isOk());}
    private ResultActions read(String path)throws Exception{return mvc.perform(get(path).header("Authorization","Bearer "+token)).andExpect(status().isOk());}
    private ResultActions postAction(String path)throws Exception{return mvc.perform(post(path).header("Authorization","Bearer "+token)).andExpect(status().isOk());}
    private void rejectPost(String path,Map<String,Object> body,String field)throws Exception{var invalid=new LinkedHashMap<>(body);invalid.put(field,"FORGED-999999");mvc.perform(post(path).header("Authorization","Bearer "+token).contentType("application/json").content(json.writeValueAsBytes(invalid))).andExpect(status().isBadRequest());}
    private void rejectPut(String path,Map<String,Object> body,String field)throws Exception{var invalid=new LinkedHashMap<>(body);invalid.put(field,"FORGED-999999");mvc.perform(put(path).header("Authorization","Bearer "+token).contentType("application/json").content(json.writeValueAsBytes(invalid))).andExpect(status().isBadRequest());}
    private static UUID id(JsonNode value){return UUID.fromString(value.path("id").asText());}
}
