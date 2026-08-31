package com.halerp.backend.security;

import com.halerp.backend.audit.application.AuditQueryService;
import com.halerp.backend.audit.api.AuditController;
import com.halerp.backend.report.api.ProfitabilityReportController;
import com.halerp.backend.report.api.ReportController;
import com.halerp.backend.report.api.dto.ReportPageResponse;
import com.halerp.backend.report.application.AdvancedReportService;
import com.halerp.backend.report.application.ProfitabilityReportService;
import com.halerp.backend.shared.security.AuthenticatedUserPrincipal;
import com.halerp.backend.user.domain.UserRole;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class BranchScopeSecurityPostgresTests {
    @Autowired AdvancedReportService advanced;
    @Autowired ProfitabilityReportService profitability;
    @Autowired AuditQueryService audit;
    @Autowired ReportController reportController;
    @Autowired ProfitabilityReportController profitabilityController;
    @Autowired AuditController auditController;
    @Autowired JdbcTemplate jdbc;

    private Fixture fixture;

    @BeforeEach
    void setUp() {
        fixture = fixture();
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void managerScopeProtectsEveryAdvancedFamilyProfitabilityAndCsvBeforeAggregation() {
        authenticate(fixture.managerA1(), fixture.organizationA(), UserRole.MANAGER);

        ReportPageResponse sales = advanced.sales(common(null), 0, 1);
        assertPage(sales, 1, 1, 1);
        assertThat(sales.content()).extracting(row -> row.get("saleNumber"))
                .containsExactly(fixture.prefix() + "-A1-SALE");
        assertThat(decimal(sales.summary().get("totalAmount"))).isEqualByComparingTo("100");

        assertThat(decimal(advanced.productSales(common(null), 0, 25).summary().get("lineRevenue")))
                .isEqualByComparingTo("100");
        assertThat(decimal(advanced.customerSales(common(null), 0, 25).summary().get("totalAmount")))
                .isEqualByComparingTo("100");
        assertThat(decimal(advanced.receipts(common(null), 0, 25).summary().get("producerPayableAmount")))
                .isEqualByComparingTo("70");
        assertThat(decimal(advanced.producerPurchases(common(null), 0, 25).summary().get("producerPayableAmount")))
                .isEqualByComparingTo("70");
        assertThat(decimal(advanced.collections(transaction(null), 0, 25).summary().get("amount")))
                .isEqualByComparingTo("10");
        assertThat(decimal(advanced.payments(transaction(null), 0, 25).summary().get("amount")))
                .isEqualByComparingTo("20");
        assertThat(decimal(advanced.receivables(true, balance(), 0, 25).summary().get("totalBalance")))
                .isEqualByComparingTo("90");
        assertThat(decimal(advanced.receivables(false, balance(), 0, 25).summary().get("totalBalance")))
                .isEqualByComparingTo("50");
        assertThat(decimal(advanced.risk(risk(), 0, 25).summary().get("receivableTotal")))
                .isEqualByComparingTo("90");

        ReportPageResponse explicit = advanced.sales(common(fixture.branchA1()), 0, 25);
        assertThat(explicit.totalElements()).isEqualTo(1);
        assertThatThrownBy(() -> advanced.sales(common(fixture.branchA2()), 0, 25))
                .isInstanceOf(AccessDeniedException.class);

        ReportPageResponse managerProfit = profitability.sales(profitFilters(null), 0, 1);
        assertPage(managerProfit, 1, 1, 1);
        assertThat(decimal(managerProfit.summary().get("revenue"))).isEqualByComparingTo("100");
        assertThat(decimal(managerProfit.summary().get("knownCost"))).isEqualByComparingTo("50");
        assertThat(decimal(managerProfit.summary().get("grossProfit"))).isEqualByComparingTo("50");
        assertThat(decimal(managerProfit.summary().get("marginPercent"))).isEqualByComparingTo("50");
        assertThat(decimal(profitability.products(profitFilters(null), 0, 25).summary().get("lineRevenue")))
                .isEqualByComparingTo("100");
        assertThat(decimal(profitability.customers(profitFilters(null), 0, 25).summary().get("revenue")))
                .isEqualByComparingTo("100");
        assertThatThrownBy(() -> profitability.sales(profitFilters(fixture.branchA2()), 0, 25))
                .isInstanceOf(AccessDeniedException.class);

        String reportCsv = new String(reportController.salesExport(null, null, null, null,
                null, fixture.prefix(), null).getBody(), StandardCharsets.UTF_8);
        assertThat(reportCsv).contains(fixture.prefix() + "-A1-SALE")
                .doesNotContain(fixture.prefix() + "-A2-SALE");
        String profitCsv = new String(profitabilityController.salesExport(null, null, null,
                null, fixture.prefix(), null, null).getBody(), StandardCharsets.UTF_8);
        assertThat(profitCsv).contains(fixture.prefix() + "-A1-SALE")
                .doesNotContain(fixture.prefix() + "-A2-SALE");
        assertThatThrownBy(() -> reportController.salesExport(null, null, fixture.branchA2(), null,
                null, fixture.prefix(), null)).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> profitabilityController.salesExport(null, null, fixture.branchA2(),
                null, fixture.prefix(), null, null)).isInstanceOf(AccessDeniedException.class);

        authenticate(fixture.admin(), fixture.organizationA(), UserRole.ORG_ADMIN);
        ReportPageResponse adminSales = advanced.sales(common(null), 0, 1);
        assertPage(adminSales, 2, 1, 2);
        assertThat(decimal(adminSales.summary().get("totalAmount"))).isEqualByComparingTo("500");
        ReportPageResponse adminProfit = profitability.sales(profitFilters(null), 0, 1);
        assertPage(adminProfit, 2, 1, 2);
        assertThat(decimal(adminProfit.summary().get("revenue"))).isEqualByComparingTo("500");
        assertThat(decimal(adminProfit.summary().get("knownCost"))).isEqualByComparingTo("150");
        assertThat(decimal(adminProfit.summary().get("grossProfit"))).isEqualByComparingTo("350");
        assertThat(decimal(adminProfit.summary().get("marginPercent"))).isEqualByComparingTo("70");
        String adminReportCsv = new String(reportController.salesExport(null, null, null, null,
                null, fixture.prefix(), null).getBody(), StandardCharsets.UTF_8);
        assertThat(adminReportCsv).contains(fixture.prefix() + "-A1-SALE", fixture.prefix() + "-A2-SALE");
        String adminProfitCsv = new String(profitabilityController.salesExport(null, null, null,
                null, fixture.prefix(), null, null).getBody(), StandardCharsets.UTF_8);
        assertThat(adminProfitCsv).contains(fixture.prefix() + "-A1-SALE", fixture.prefix() + "-A2-SALE");

        authenticate(fixture.managerA2(), fixture.organizationA(), UserRole.MANAGER);
        assertThat(decimal(advanced.sales(common(null), 0, 25).summary().get("totalAmount")))
                .isEqualByComparingTo("400");
        assertThat(decimal(profitability.sales(profitFilters(null), 0, 25).summary().get("revenue")))
                .isEqualByComparingTo("400");
        String managerA2Csv = new String(reportController.salesExport(null, null, null, null,
                null, fixture.prefix(), null).getBody(), StandardCharsets.UTF_8);
        assertThat(managerA2Csv).contains(fixture.prefix() + "-A2-SALE")
                .doesNotContain(fixture.prefix() + "-A1-SALE");
        String managerA2ProfitCsv = new String(profitabilityController.salesExport(null, null, null,
                null, fixture.prefix(), null, null).getBody(), StandardCharsets.UTF_8);
        assertThat(managerA2ProfitCsv).contains(fixture.prefix() + "-A2-SALE")
                .doesNotContain(fixture.prefix() + "-A1-SALE");

        authenticate(fixture.salesUser(), fixture.organizationA(), UserRole.SALES);
        assertThatThrownBy(() -> advanced.sales(common(null), 0, 25))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void managerAuditScopeIncludesAccessibleAndOrganizationEventsButNeverOtherBranchesOrTenants() {
        authenticate(fixture.managerA1(), fixture.organizationA(), UserRole.MANAGER);

        var manager = audit.search(null, null, null, null, null, null, null, null, 0, 25);
        assertThat(manager.getTotalElements()).isEqualTo(2);
        assertThat(manager.getContent()).extracting(row -> row.branchId())
                .containsExactlyInAnyOrder(fixture.branchA1(), null);
        assertThat(manager.getContent()).extracting(row -> row.entityId())
                .doesNotContain(fixture.auditA2(), fixture.auditUnsafeNull(), fixture.auditOtherTenant());
        assertThat(audit.search(null, null, null, null, null,
                com.halerp.backend.audit.domain.AuditEntityType.TREASURY_TRANSFER,
                null, null, 0, 25).getTotalElements()).isZero();

        var explicit = audit.search(null, null, null, null, fixture.branchA1(), null, null, null, 0, 1);
        assertThat(explicit.getTotalElements()).isEqualTo(1);
        assertThat(explicit.getTotalPages()).isEqualTo(1);
        assertThat(explicit.getContent().getFirst().entityId()).isEqualTo(fixture.auditA1());
        assertThatThrownBy(() -> audit.search(null, null, null, null, fixture.branchA2(),
                null, null, null, 0, 25)).isInstanceOf(AccessDeniedException.class);

        authenticate(fixture.managerA2(), fixture.organizationA(), UserRole.MANAGER);
        var managerA2 = audit.search(null, null, null, null, null, null, null, null, 0, 25);
        assertThat(managerA2.getTotalElements()).isEqualTo(2);
        assertThat(managerA2.getContent()).extracting(row -> row.branchId())
                .containsExactlyInAnyOrder(fixture.branchA2(), null);
        assertThat(managerA2.getContent()).extracting(row -> row.entityId())
                .doesNotContain(fixture.auditA1(), fixture.auditUnsafeNull(), fixture.auditOtherTenant());

        authenticate(fixture.admin(), fixture.organizationA(), UserRole.ORG_ADMIN);
        var admin = audit.search(null, null, null, null, null, null, null, null, 0, 2);
        assertThat(admin.getTotalElements()).isEqualTo(4);
        assertThat(admin.getTotalPages()).isEqualTo(2);
        assertThat(admin.getContent()).hasSize(2);
        assertThat(admin.getContent()).extracting(row -> row.entityId())
                .doesNotContain(fixture.auditOtherTenant());
        assertThat(audit.search(null, null, null, null, null,
                com.halerp.backend.audit.domain.AuditEntityType.TREASURY_TRANSFER,
                fixture.auditUnsafeNull(), null, 0, 25).getTotalElements()).isEqualTo(1);

        authenticate(fixture.salesUser(), fixture.organizationA(), UserRole.SALES);
        assertThatThrownBy(() -> auditController.search(null, null, null, null, null,
                null, null, null, 0, 25)).isInstanceOf(AccessDeniedException.class);
    }

    private Fixture fixture() {
        String prefix = "P30-" + UUID.randomUUID().toString().substring(0, 8);
        UUID organizationA = UUID.randomUUID(), organizationB = UUID.randomUUID();
        UUID companyA = UUID.randomUUID(), companyB = UUID.randomUUID();
        UUID branchA1 = UUID.randomUUID(), branchA2 = UUID.randomUUID(), branchB1 = UUID.randomUUID();
        UUID managerA1 = UUID.randomUUID(), managerA2 = UUID.randomUUID(), admin = UUID.randomUUID();
        UUID salesUser = UUID.randomUUID(), otherTenantUser = UUID.randomUUID();
        organization(organizationA, prefix + "A"); organization(organizationB, prefix + "B");
        company(companyA, organizationA, prefix + " Company A"); company(companyB, organizationB, prefix + " Company B");
        branch(branchA1, companyA, prefix + " A1", prefix + "A1");
        branch(branchA2, companyA, prefix + " A2", prefix + "A2");
        branch(branchB1, companyB, prefix + " B1", prefix + "B1");
        user(managerA1, organizationA, prefix + "-m1", "MANAGER", branchA1);
        user(managerA2, organizationA, prefix + "-m2", "MANAGER", branchA2);
        user(admin, organizationA, prefix + "-admin", "ORG_ADMIN", null);
        user(salesUser, organizationA, prefix + "-sales", "SALES", branchA1);
        user(otherTenantUser, organizationB, prefix + "-other", "MANAGER", branchB1);

        UUID customer = UUID.randomUUID(), producer = UUID.randomUUID(), product = UUID.randomUUID();
        update("insert into customers(id,organization_id,customer_type,name,created_at,updated_at) values (?,?,'COMPANY',?,now(),now())",
                customer, organizationA, prefix + " CUSTOMER");
        update("insert into producers(id,organization_id,producer_type,name,created_at,updated_at) values (?,?,'INDIVIDUAL',?,now(),now())",
                producer, organizationA, prefix + " PRODUCER");
        update("insert into products(id,organization_id,code,name,search_text,default_unit,created_at,updated_at) values (?,?,?,?,?, 'KG',now(),now())",
                product, organizationA, prefix, prefix + " PRODUCT", prefix + " " + prefix + " PRODUCT");

        BranchBusiness a1 = business(prefix + "-A1", organizationA, companyA, branchA1, customer, producer,
                product, managerA1, new BigDecimal("5"), new BigDecimal("20"), new BigDecimal("10"),
                new BigDecimal("70"), new BigDecimal("10"), new BigDecimal("20"));
        BranchBusiness a2 = business(prefix + "-A2", organizationA, companyA, branchA2, customer, producer,
                product, managerA2, new BigDecimal("10"), new BigDecimal("40"), new BigDecimal("10"),
                new BigDecimal("300"), new BigDecimal("40"), new BigDecimal("30"));

        UUID customerAccount = UUID.randomUUID(), producerAccount = UUID.randomUUID();
        update("insert into financial_accounts(id,organization_id,party_type,party_id,created_at) values (?,?,'CUSTOMER',?,now()),(?,?,'PRODUCER',?,now())",
                customerAccount, organizationA, customer, producerAccount, organizationA, producer);
        movement(organizationA, customerAccount, "CUSTOMER_SALE", a1.sale(), a1.revenue());
        movement(organizationA, customerAccount, "CUSTOMER_COLLECTION", a1.collection(), a1.collectionAmount().negate());
        movement(organizationA, customerAccount, "CUSTOMER_SALE", a2.sale(), a2.revenue());
        movement(organizationA, customerAccount, "CUSTOMER_COLLECTION", a2.collection(), a2.collectionAmount().negate());
        movement(organizationA, producerAccount, "PRODUCER_PURCHASE", a1.receipt(), a1.payable());
        movement(organizationA, producerAccount, "PRODUCER_PAYMENT", a1.payment(), a1.paymentAmount().negate());
        movement(organizationA, producerAccount, "PRODUCER_PURCHASE", a2.receipt(), a2.payable());
        movement(organizationA, producerAccount, "PRODUCER_PAYMENT", a2.payment(), a2.paymentAmount().negate());
        update("insert into customer_risk_profiles(id,organization_id,customer_id,status,reason,valid_from,valid_to,created_by_user_id,updated_by_user_id,created_at,updated_at) values (?,?,?,'WARNING','P30',current_date-1,current_date+1,?,?,now(),now())",
                UUID.randomUUID(), organizationA, customer, admin, admin);

        UUID auditA1 = UUID.randomUUID(), auditA2 = UUID.randomUUID(), auditOrganization = UUID.randomUUID();
        UUID auditUnsafeNull = UUID.randomUUID();
        UUID auditOtherTenant = UUID.randomUUID();
        auditEvent(UUID.randomUUID(), organizationA, branchA1, managerA1, "SALE", auditA1);
        auditEvent(UUID.randomUUID(), organizationA, branchA2, managerA2, "SALE", auditA2);
        auditEvent(UUID.randomUUID(), organizationA, null, admin, "COMPANY", auditOrganization);
        auditEvent(UUID.randomUUID(), organizationA, null, admin, "TREASURY_TRANSFER", auditUnsafeNull);
        auditEvent(UUID.randomUUID(), organizationB, branchB1, otherTenantUser, "SALE", auditOtherTenant);
        return new Fixture(prefix, organizationA, branchA1, branchA2, managerA1, managerA2, admin, salesUser,
                auditA1, auditA2, auditOrganization, auditUnsafeNull, auditOtherTenant);
    }

    private BranchBusiness business(String code, UUID organization, UUID company, UUID branch, UUID customer,
            UUID producer, UUID product, UUID actor, BigDecimal quantity, BigDecimal unitPrice,
            BigDecimal unitCost, BigDecimal payable, BigDecimal collectionAmount, BigDecimal paymentAmount) {
        UUID receipt = UUID.randomUUID(), receiptItem = UUID.randomUUID(), lot = UUID.randomUUID();
        UUID sale = UUID.randomUUID(), saleItem = UUID.randomUUID(), allocation = UUID.randomUUID();
        UUID collection = UUID.randomUUID(), payment = UUID.randomUUID();
        BigDecimal revenue = quantity.multiply(unitPrice);
        update("insert into goods_receipts(id,organization_id,company_id,branch_id,producer_id,receipt_number,receipt_date,status,purchase_subtotal,charge_total,producer_payable_amount,created_at,updated_at) values (?,?,?,?,?,?,current_date,'COMPLETED',?,0,?,now(),now())",
                receipt, organization, company, branch, producer, code + "-RECEIPT", payable, payable);
        update("insert into goods_receipt_items(id,goods_receipt_id,product_id,quantity,unit,unit_cost) values (?,?,?,?,'KG',?)",
                receiptItem, receipt, product, quantity, unitCost);
        update("insert into lots(id,organization_id,company_id,branch_id,producer_id,product_id,goods_receipt_id,goods_receipt_item_id,origin_type,lot_number,received_quantity,unit,received_at,active) values (?,?,?,?,?,?,?,?,'GOODS_RECEIPT',?,?,'KG',now(),true)",
                lot, organization, company, branch, producer, product, receipt, receiptItem, code + "-LOT", quantity);
        update("insert into sales(id,organization_id,company_id,branch_id,customer_id,sale_number,sale_date,status,subtotal,charge_total,total_amount,created_at,updated_at) values (?,?,?,?,?,?,current_date,'COMPLETED',?,0,?,now(),now())",
                sale, organization, company, branch, customer, code + "-SALE", revenue, revenue);
        update("insert into sale_items(id,sale_id,product_id,quantity,unit,unit_price,line_total) values (?,?,?,?,'KG',?,?)",
                saleItem, sale, product, quantity, unitPrice, revenue);
        update("insert into sale_item_lot_allocations(id,sale_item_id,lot_id,quantity,created_at) values (?,?,?,?,now())",
                allocation, saleItem, lot, quantity);
        update("insert into customer_collections(id,organization_id,company_id,branch_id,customer_id,amount,collection_date,payment_method,reference_number,status,created_at,updated_at) values (?,?,?,?,?,?,current_date,'CASH',?,'COMPLETED',now(),now())",
                collection, organization, company, branch, customer, collectionAmount, code + "-COLLECTION");
        update("insert into producer_payments(id,organization_id,company_id,branch_id,producer_id,amount,payment_date,payment_method,reference_number,status,created_at,updated_at) values (?,?,?,?,?,?,current_date,'CASH',?,'COMPLETED',now(),now())",
                payment, organization, company, branch, producer, paymentAmount, code + "-PAYMENT");
        return new BranchBusiness(sale, receipt, collection, payment, revenue, payable, collectionAmount, paymentAmount);
    }

    private void organization(UUID id, String code) {
        update("insert into organizations(id,name,code,active,created_at,updated_at) values (?,?,?,true,now(),now())",
                id, code, code);
    }

    private void company(UUID id, UUID organization, String name) {
        update("insert into companies(id,organization_id,name,active,created_at,updated_at) values (?,?,?,true,now(),now())",
                id, organization, name);
    }

    private void branch(UUID id, UUID company, String name, String code) {
        update("insert into branches(id,company_id,name,code,city,active,created_at,updated_at) values (?,?,?,?, 'İstanbul',true,now(),now())",
                id, company, name, code);
    }

    private void user(UUID id, UUID organization, String username, String role, UUID branch) {
        update("insert into app_users(id,organization_id,username,password_hash,first_name,last_name,active,security_version,created_at,updated_at) values (?,?,?,'x','P30','User',true,0,now(),now())",
                id, organization, username);
        update("insert into user_roles(user_id,role) values (?,?)", id, role);
        if (branch != null) update("insert into user_branch_access(id,user_id,branch_id,created_at) values (?,?,?,now())",
                UUID.randomUUID(), id, branch);
    }

    private void movement(UUID organization, UUID account, String type, UUID reference, BigDecimal amount) {
        String referenceType = switch (type) {
            case "CUSTOMER_SALE" -> "SALE";
            case "CUSTOMER_COLLECTION" -> "CUSTOMER_COLLECTION";
            case "PRODUCER_PURCHASE" -> "GOODS_RECEIPT";
            case "PRODUCER_PAYMENT" -> "PRODUCER_PAYMENT";
            default -> throw new IllegalArgumentException(type);
        };
        update("insert into financial_movements(id,organization_id,financial_account_id,movement_type,amount,movement_date,reference_type,reference_id,created_at) values (?,?,?,?,?,current_date,?,?,now())",
                UUID.randomUUID(), organization, account, type, amount, referenceType, reference);
    }

    private void auditEvent(UUID id, UUID organization, UUID branch, UUID actor, String entityType, UUID entityId) {
        update("insert into audit_events(id,organization_id,branch_id,actor_user_id,entity_type,entity_id,action,occurred_at) values (?,?,?,?,?,?,'CREATE',?)",
                id, organization, branch, actor, entityType, entityId, java.sql.Timestamp.from(Instant.now()));
    }

    private void authenticate(UUID user, UUID organization, UserRole role) {
        var principal = new AuthenticatedUserPrincipal(user, organization, "p30", Set.of(role));
        var authentication = new UsernamePasswordAuthenticationToken(principal, null,
                List.of(new SimpleGrantedAuthority("ROLE_" + role.name())));
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }

    private Map<String, Object> common(UUID branch) {
        Map<String, Object> result = new HashMap<>();
        for (String key : List.of("fromDate", "toDate", "branchId", "status", "customerId",
                "producerId", "number", "productId", "search")) result.put(key, null);
        result.put("branchId", branch); result.put("search", fixture.prefix());
        return result;
    }

    private Map<String, Object> transaction(UUID branch) {
        Map<String, Object> result = common(branch);
        result.put("partyId", null); result.put("paymentMethod", null); result.put("treasuryAccountId", null);
        return result;
    }

    private Map<String, Object> balance() {
        Map<String, Object> result = new HashMap<>();
        result.put("search", fixture.prefix()); result.put("positiveOnly", true);
        return result;
    }

    private Map<String, Object> risk() {
        Map<String, Object> result = balance();
        result.put("positiveOnly", false); result.put("configuredStatus", "WARNING");
        result.put("effectiveStatus", "WARNING");
        return result;
    }

    private Map<String, Object> profitFilters(UUID branch) {
        Map<String, Object> result = new HashMap<>();
        for (String key : List.of("fromDate", "toDate", "branchId", "customerId", "saleNumber",
                "productId", "search", "costComplete")) result.put(key, null);
        result.put("branchId", branch); result.put("saleNumber", fixture.prefix());
        result.put("search", fixture.prefix());
        return result;
    }

    private void update(String sql, Object... args) { jdbc.update(sql, args); }
    private static BigDecimal decimal(Object value) { return new BigDecimal(String.valueOf(value)); }

    private static void assertPage(ReportPageResponse page, long total, int size, int totalPages) {
        assertThat(page.number()).isZero(); assertThat(page.size()).isEqualTo(size);
        assertThat(page.totalElements()).isEqualTo(total); assertThat(page.totalPages()).isEqualTo(totalPages);
        assertThat(page.first()).isTrue(); assertThat(page.last()).isEqualTo(totalPages <= 1);
    }

    private record BranchBusiness(UUID sale, UUID receipt, UUID collection, UUID payment,
            BigDecimal revenue, BigDecimal payable, BigDecimal collectionAmount, BigDecimal paymentAmount) {}
    private record Fixture(String prefix, UUID organizationA, UUID branchA1, UUID branchA2,
            UUID managerA1, UUID managerA2, UUID admin, UUID salesUser, UUID auditA1, UUID auditA2,
            UUID auditOrganization, UUID auditUnsafeNull, UUID auditOtherTenant) {}
}
