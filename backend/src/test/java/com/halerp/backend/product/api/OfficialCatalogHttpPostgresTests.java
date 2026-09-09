package com.halerp.backend.product.api;

import com.halerp.backend.auth.api.dto.LoginRequest;
import com.halerp.backend.auth.application.AuthService;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.organization.persistence.OrganizationRepository;
import com.halerp.backend.platform.api.dto.*;
import com.halerp.backend.platform.application.*;
import com.halerp.backend.platform.domain.*;
import com.halerp.backend.platform.persistence.PlatformUserRepository;
import com.halerp.backend.product.application.OfficialCatalogService;
import com.halerp.backend.product.persistence.ProductRepository;
import com.halerp.backend.shared.security.AuthenticatedUserPrincipal;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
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

@SpringBootTest
@Transactional
class OfficialCatalogHttpPostgresTests {
    @Autowired WebApplicationContext context;
    @Autowired FilterChainProxy security;
    @Autowired PlatformUserRepository platformUsers;
    @Autowired PasswordEncoder passwords;
    @Autowired PlatformCatalogService platformCatalog;
    @Autowired PlatformProvisioningService provisioning;
    @Autowired AuthService auth;
    @Autowired OrganizationRepository organizations;
    @Autowired ProductRepository products;
    @Autowired OfficialCatalogService catalog;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    @Autowired jakarta.persistence.EntityManager entityManager;
    private MockMvc mvc;
    private UUID org,branch,otherOrg;
    private String token,otherToken;

    @BeforeEach void setup() {
        mvc=MockMvcBuilders.webAppContextSetup(context).addFilters(security).build();
        String suffix=UUID.randomUUID().toString().substring(0,8), password="N"+UUID.randomUUID()+"a1";
        PlatformUser platform=platformUsers.saveAndFlush(new PlatformUser("official-platform-"+suffix,null,
                passwords.encode(password),"Official","Test"));
        platformPrincipal(platform);
        // Existing provisioning contract is used unchanged, including its required commercial fixture.
        var pkg=platformCatalog.create(new PlatformProductRequest("OFF-PKG-"+suffix,"Fixture",null,null,1,0,true,null));
        platformCatalog.addPrice(pkg.id(),new PlatformPriceRequest(BigDecimal.ONE,new BigDecimal("20"),"TRY",LocalDate.now(PlatformCatalogService.BUSINESS_ZONE),null));
        platformCatalog.changeStatus(pkg.id(),PlatformProductStatus.ACTIVE);
        var first=request("OFF-A-"+suffix,password,pkg.id());
        var tenant=provisioning.provision(first);org=tenant.organizationId();branch=tenant.branchId();
        var second=request("OFF-B-"+suffix,password,pkg.id());
        otherOrg=provisioning.provision(second).organizationId();
        token=auth.login(new LoginRequest(first.organizationCode(),first.adminUsername(),password)).accessToken();
        otherToken=auth.login(new LoginRequest(second.organizationCode(),second.adminUsername(),password)).accessToken();
        SecurityContextHolder.clearContext();
    }
    @AfterEach void clearSecurity() { SecurityContextHolder.clearContext(); }

    @Test void provisionedAndExistingOrganizationsSeeTheSharedCatalogWithoutBootstrapRows() throws Exception {
        assertThat(products.findAllByOrganizationIdOrderByNameAsc(org)).isEmpty();
        read(org,"",token).andExpect(jsonPath("$.totalElements").value(170));
        read(otherOrg,"",otherToken).andExpect(jsonPath("$.totalElements").value(170));
        Organization existing=organizations.saveAndFlush(new Organization("Existing organization","EXIST-"+UUID.randomUUID()));
        var principal=new AuthenticatedUserPrincipal(UUID.randomUUID(),existing.getId(),"existing-admin",Set.of(com.halerp.backend.user.domain.UserRole.ORG_ADMIN));
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(principal,null,List.of(new SimpleGrantedAuthority("ROLE_ORG_ADMIN"))));
        assertThat(catalog.search(existing.getId(),"",null,0,20).totalElements()).isEqualTo(170);
        assertThat(catalog.search(existing.getId(),"",null,0,20).totalElements()).isEqualTo(170);
        assertThat(products.findAllByOrganizationIdOrderByNameAsc(existing.getId())).isEmpty();
    }

    @Test void productAndVariantSearchPreserveOfficialHierarchyAndTurkishCharacters() throws Exception {
        read(org,"domates",token).andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].name").value("DOMATES"))
                .andExpect(jsonPath("$.content[0].variants.length()").value(9))
                .andExpect(jsonPath("$.content[0].variants[0].name").value("YEŞİL(TURŞU)"));
        read(org,"salkım",token).andExpect(jsonPath("$.content[0].name").value("DOMATES"))
                .andExpect(jsonPath("$.content[0].variants[0].name").value("SALKIM"));
        read(org,"biber, dolmalık",token).andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].name").value("BİBER, DOLMALIK"));
        read(org,"dereotu",token).andExpect(jsonPath("$.content[0].variants[0].notificationUnit").value("Bağ"));
        read(org,"%",token).andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test void activationIsTenantScopedIdempotentAndNeverMergesNameOrCodeCollisions() throws Exception {
        UUID variant=variant("DOMATES","CHERRY");
        String key=jdbc.queryForObject("select source_key from official_product_variants where id=?",String.class,variant);
        String code=key.replace("HKS_TEBLIG:","TBL-").replace(':','-');
        var custom=create("/api/organizations/"+org+"/products",Map.of("code",code,"name","Domates","defaultUnit","BAG"));
        var enabled=configure(org,variant,true,token);
        UUID id=id(enabled);
        assertThat(enabled.path("code").asText()).isEqualTo(code+"-1");
        assertThat(enabled.path("source").asText()).isEqualTo("HKS_TEBLIG");
        assertThat(id(configure(org,variant,true,token))).isEqualTo(id);
        configure(org,variant,false,token);
        read(org,"cherry",token).andExpect(jsonPath("$.content[0].variants[0].active").value(false));
        mvc.perform(get(path(org)).param("query","cherry").param("active","true").header("Authorization","Bearer "+token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get(path(org)).param("query","cherry").param("active","false").header("Authorization","Bearer "+token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1));
        var other=configure(otherOrg,variant,true,otherToken);
        assertThat(id(other)).isNotEqualTo(id);
        read(org,"cherry",token).andExpect(jsonPath("$.content[0].variants[0].active").value(false));
        read(otherOrg,"cherry",otherToken).andExpect(jsonPath("$.content[0].variants[0].active").value(true));
        getProduct(id(custom),token).andExpect(jsonPath("$.name").value("Domates"))
                .andExpect(jsonPath("$.defaultUnit").value("BAG")).andExpect(jsonPath("$.source").value("CUSTOM"))
                .andExpect(jsonPath("$.officialVariantId").isEmpty());
        assertThat(products.findAllByOrganizationIdAndOfficialVariantIsNotNull(org)).hasSize(1);
        entityManager.flush(); // Inspect audit rows inside the outer rollback-only test transaction.
        assertThat(jdbc.queryForObject("select count(*) from audit_events where entity_id=?",Integer.class,id)).isEqualTo(2);
    }

    @Test void catalogAndOperationalProductsRejectCrossTenantAccessAtHttpAndServiceBoundaries() throws Exception {
        UUID variant=variant("DOMATES","CHERRY"), product=id(configure(org,variant,true,token));
        mvc.perform(get(path(otherOrg)).header("Authorization","Bearer "+token)).andExpect(status().isForbidden());
        mvc.perform(put(configuration(otherOrg,variant)).header("Authorization","Bearer "+token)
                .contentType("application/json").content("{\"active\":false}")).andExpect(status().isForbidden());
        mvc.perform(get("/api/products/"+product).header("Authorization","Bearer "+otherToken)).andExpect(status().isForbidden());
        var principal=new AuthenticatedUserPrincipal(UUID.randomUUID(),org,"admin",Set.of(com.halerp.backend.user.domain.UserRole.ORG_ADMIN));
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(principal,null,List.of(new SimpleGrantedAuthority("ROLE_ORG_ADMIN"))));
        assertThatThrownBy(() -> catalog.search(otherOrg,"",null,0,20)).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> catalog.configure(otherOrg,variant,false)).isInstanceOf(AccessDeniedException.class);
    }

    @Test void customizationPreservesOfficialIdentitySearchAndSeparateNotificationUnit() throws Exception {
        UUID variant=variant("DOMATES","CHERRY"),product=id(configure(org,variant,true,token));
        mvc.perform(put("/api/products/"+product).header("Authorization","Bearer "+token).contentType("application/json")
                .content(json.writeValueAsBytes(Map.of("name","İşletme özel adı","defaultUnit","CRATE"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.notificationUnit").value("Kg"))
                .andExpect(jsonPath("$.officialVariantName").value("CHERRY"));
        mvc.perform(get("/api/organizations/"+org+"/products/search").param("query","cherry").header("Authorization","Bearer "+token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content[0].id").value(product.toString()));
        configure(org,variant,false,token);configure(org,variant,true,token);
        getProduct(product,token).andExpect(jsonPath("$.name").value("İşletme özel adı"))
                .andExpect(jsonPath("$.defaultUnit").value("CRATE"));
    }

    @ParameterizedTest
    @CsvSource({"DOMATES,CHERRY,KG","AVOKADO,AVAKADO,PIECE","DEREOTU,DEREOTU,BUNCH"})
    void officialProductRunsThroughReceiptLotsFifoSaleAndUnitHistoryGuard(String name,String variety,String unit) throws Exception {
        UUID product=id(configure(org,variant(name,variety),true,token));
        UUID producer=id(create("/api/organizations/"+org+"/producers",Map.of("producerType","COMPANY","name","Producer")));
        UUID customer=id(create("/api/organizations/"+org+"/customers",Map.of("customerType","COMPANY","name","Customer")));
        List<UUID> receipts=new ArrayList<>();
        for(int index=0;index<2;index++) {
            var receipt=create("/api/branches/"+branch+"/goods-receipts",Map.of("producerId",producer,"receiptDate",LocalDate.now().minusDays(2-index).toString(),
                    "items",List.of(Map.of("productId",product,"quantity","10","unit",unit,"unitCost",index==0?"2":"3"))));
            receipts.add(id(receipt));
            action("/api/goods-receipts/"+id(receipt)+"/complete");
        }
        var sale=create("/api/branches/"+branch+"/sales",Map.of("customerId",customer,"saleDate",LocalDate.now().toString(),
                "items",List.of(Map.of("productId",product,"quantity","15","unit",unit,"unitPrice","5"))));
        action("/api/sales/"+id(sale)+"/complete");
        assertThat(jdbc.queryForObject("select sum(quantity) from inventory_movements where product_id=?",BigDecimal.class,product)).isEqualByComparingTo("5");
        assertThat(jdbc.queryForObject("select sum(m.quantity) from inventory_movements m join lots l on l.id=m.lot_id where l.goods_receipt_id=?",BigDecimal.class,receipts.get(0))).isEqualByComparingTo("0");
        assertThat(jdbc.queryForObject("select count(*) from lots where product_id=? and unit=?",Integer.class,product,unit)).isEqualTo(2);
        mvc.perform(put("/api/products/"+product).header("Authorization","Bearer "+token).contentType("application/json")
                .content(json.writeValueAsBytes(Map.of("name",name,"defaultUnit","BOX")))).andExpect(status().isConflict());
    }

    private PlatformProvisioningRequest request(String code,String password,UUID pkg) {
        return new PlatformProvisioningRequest(code,"Catalog tenant","Company",null,null,null,null,null,"MAIN","Main","City",null,null,null,
                "admin-"+code,null,password,"Catalog","Admin",pkg,Instant.now().minusSeconds(60));
    }
    private void platformPrincipal(PlatformUser platform) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(AuthenticatedUserPrincipal.platform(platform.getId(),platform.getUsername()),null,List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN"))));
    }
    private UUID variant(String product,String name) { return jdbc.queryForObject("select v.id from official_product_variants v join official_products p on p.id=v.product_id where p.name=? and v.name=?",UUID.class,product,name); }
    private static String path(UUID org) { return "/api/organizations/"+org+"/official-products"; }
    private static String configuration(UUID org,UUID variant) { return path(org)+"/variants/"+variant+"/configuration"; }
    private ResultActions read(UUID org,String query,String credential) throws Exception { return mvc.perform(get(path(org)).param("query",query).header("Authorization","Bearer "+credential)).andExpect(status().isOk()); }
    private ResultActions getProduct(UUID product,String credential) throws Exception { return mvc.perform(get("/api/products/"+product).header("Authorization","Bearer "+credential)).andExpect(status().isOk()); }
    private JsonNode configure(UUID org,UUID variant,boolean active,String credential) throws Exception {
        return json.readTree(mvc.perform(put(configuration(org,variant)).header("Authorization","Bearer "+credential).contentType("application/json").content(json.writeValueAsBytes(Map.of("active",active))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray());
    }
    private JsonNode create(String path,Map<String,Object> body) throws Exception {
        return json.readTree(mvc.perform(post(path).header("Authorization","Bearer "+token).contentType("application/json").content(json.writeValueAsBytes(body)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsByteArray());
    }
    private void action(String path) throws Exception { mvc.perform(post(path).header("Authorization","Bearer "+token)).andExpect(status().isOk()); }
    private static UUID id(JsonNode value) { return UUID.fromString(value.path("id").asText()); }
}
