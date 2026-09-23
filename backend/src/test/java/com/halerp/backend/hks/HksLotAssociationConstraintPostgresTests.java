package com.halerp.backend.hks;

import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

/**
 * Exercises the V45 hks_lot_associations schema directly over JDBC: composite tenant foreign
 * keys to hks_accounts/hks_kunyes/lots, the new lots.uk_lots_tenant_identity constraint, the
 * at-most-one-ACTIVE-per-künye-and-lot partial unique index, quantity/unit/release CHECK
 * constraints, the self-reference guard on corrections, and that audit_events now accepts
 * HKS_LOT_ASSOCIATION.
 */
@SpringBootTest
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class HksLotAssociationConstraintPostgresTests {
    private static final String SCHEMA = "hks_lot_assoc_constraints_" + UUID.randomUUID().toString().replace("-", "");
    @Autowired DataSource dataSource;
    @Autowired JdbcTemplate jdbc;
    @Autowired PlatformTransactionManager transactionManager;

    private UUID orgA;
    private UUID orgB;
    private UUID accountA;
    private UUID accountBOtherOrg;
    private UUID userA;
    private UUID kunyeA;
    private UUID kunyeOtherAccount;
    private UUID lotA;
    private UUID lotOtherOrg;

    @DynamicPropertySource static void isolated(DynamicPropertyRegistry properties) {
        properties.add("spring.flyway.schemas", () -> SCHEMA);
        properties.add("spring.flyway.default-schema", () -> SCHEMA);
        properties.add("spring.jpa.properties.hibernate.default_schema", () -> SCHEMA);
        properties.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        properties.add("spring.datasource.hikari.connection-init-sql", () -> "SET search_path TO public");
    }

    @BeforeAll void seedTenantsAndPhysicalLots() {
        orgA = UUID.randomUUID();
        orgB = UUID.randomUUID();
        insertOrganization(orgA, "Lot Assoc Org A", "LOTASSOCORGA");
        insertOrganization(orgB, "Lot Assoc Org B", "LOTASSOCORGB");
        accountA = UUID.randomUUID();
        accountBOtherOrg = UUID.randomUUID();
        insertHksAccount(accountA, orgA);
        insertHksAccount(accountBOtherOrg, orgB);
        userA = UUID.randomUUID();
        jdbc.update("insert into " + SCHEMA + ".app_users(id,organization_id,username,password_hash,first_name,last_name,active,security_version,created_at,updated_at) "
                + "values(?,?,?,?,?,?,true,0,now(),now())", userA, orgA, "lot-assoc-test-user", "x", "Lot", "Tester");
        kunyeA = insertKunye(orgA, accountA, "K-LOT-A");
        kunyeOtherAccount = insertKunye(orgB, accountBOtherOrg, "K-LOT-B");
        lotA = insertLot(orgA, "LOTASSOC-A");
        lotOtherOrg = insertLot(orgB, "LOTASSOC-B");
    }

    @Test void rejectsAssociationWhoseLotBelongsToAnotherOrganization() {
        UUID id = UUID.randomUUID();
        assertThatThrownBy(() -> insertAssociation(id, orgA, accountA, kunyeA, lotOtherOrg, "10.000", "KG", "ACTIVE", null))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(count("select count(*) from " + SCHEMA + ".hks_lot_associations where id=?", id)).isZero();
    }

    @Test void rejectsAssociationWhoseKunyeBelongsToAnotherAccount() {
        UUID id = UUID.randomUUID();
        assertThatThrownBy(() -> insertAssociation(id, orgA, accountA, kunyeOtherAccount, lotA, "10.000", "KG", "ACTIVE", null))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(count("select count(*) from " + SCHEMA + ".hks_lot_associations where id=?", id)).isZero();
    }

    @Test void enforcesAtMostOneActiveAssociationPerKunyeAndLotButAllowsHistory() {
        // Uses its own künye (rather than the shared kunyeA/lotA pair other tests in this class
        // also target with an ACTIVE row) so this test's outcome never depends on execution order
        // against validRowRoundTripsAndAuditEventsAcceptHksLotAssociationEntityType or any future
        // test that inserts an ACTIVE row for kunyeA/lotA and leaves it in place.
        UUID dedicatedKunye = insertKunye(orgA, accountA, "K-LOT-DEDICATED");
        UUID first = UUID.randomUUID();
        insertAssociation(first, orgA, accountA, dedicatedKunye, lotA, "5.000", "KG", "ACTIVE", null);
        UUID duplicate = UUID.randomUUID();
        assertThatThrownBy(() -> insertAssociation(duplicate, orgA, accountA, dedicatedKunye, lotA, "3.000", "KG", "ACTIVE", null))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(count("select count(*) from " + SCHEMA + ".hks_lot_associations where kunye_id=? and lot_id=? and status='ACTIVE'",
                dedicatedKunye, lotA)).isEqualTo(1);
        // Releasing the active row (rather than leaving it active) is what must legitimately open
        // the door to a new ACTIVE row for the same künye/lot pair.
        jdbc.update("update " + SCHEMA + ".hks_lot_associations set status='RELEASED',released_at=now(),"
                + "released_by_user_id=?,release_reason=? where id=?", userA, "Test release reason", first);
        UUID replacement = UUID.randomUUID();
        insertAssociation(replacement, orgA, accountA, dedicatedKunye, lotA, "5.000", "KG", "ACTIVE", null);
        // The released row is preserved as history, not deleted or overwritten.
        assertThat(count("select count(*) from " + SCHEMA + ".hks_lot_associations where id=? and status='RELEASED'",
                first)).isEqualTo(1);
        // A CORRECTED historical row for the same künye/lot pair does not collide with the active one.
        UUID corrected = UUID.randomUUID();
        insertAssociation(corrected, orgA, accountA, dedicatedKunye, lotA, "5.000", "KG", "CORRECTED", replacement);
        assertThat(count("select count(*) from " + SCHEMA + ".hks_lot_associations where kunye_id=? and lot_id=?",
                dedicatedKunye, lotA)).isEqualTo(3);
        assertThat(count("select count(*) from " + SCHEMA + ".hks_lot_associations where kunye_id=? and lot_id=? and status='ACTIVE'",
                dedicatedKunye, lotA)).isEqualTo(1);
    }

    @Test void rejectsNonPositiveQuantityAndInvalidUnit() {
        UUID id = UUID.randomUUID();
        assertThatThrownBy(() -> insertAssociation(id, orgA, accountA, kunyeA, lotA, "0", "KG", "ACTIVE", null))
                .isInstanceOf(DataIntegrityViolationException.class);
        UUID id2 = UUID.randomUUID();
        assertThatThrownBy(() -> insertAssociation(id2, orgA, accountA, kunyeA, lotA, "5.000", "LITER", "ACTIVE", null))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test void rejectsReleasedRowWithoutReleaseEvidence() {
        UUID id = UUID.randomUUID();
        assertThatThrownBy(() -> jdbc.update("insert into " + SCHEMA + ".hks_lot_associations("
                        + "id,organization_id,account_id,kunye_id,lot_id,associated_quantity,associated_unit,status,"
                        + "created_by_user_id,created_at,updated_at) values(?,?,?,?,?,5.000,'KG','RELEASED',?,now(),now())",
                id, orgA, accountA, kunyeA, lotA, userA))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test void rejectsDirectSelfCorrection() {
        UUID id = UUID.randomUUID();
        assertThatThrownBy(() -> insertAssociation(id, orgA, accountA, kunyeA, lotA, "5.000", "KG", "ACTIVE", id))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test void validRowRoundTripsAndAuditEventsAcceptHksLotAssociationEntityType() {
        UUID id = UUID.randomUUID();
        insertAssociation(id, orgA, accountA, kunyeA, lotA, "7.500", "KG", "ACTIVE", null);
        assertThat(count("select count(*) from " + SCHEMA + ".hks_lot_associations where id=? and status='ACTIVE'", id)).isEqualTo(1);

        UUID auditId = UUID.randomUUID();
        jdbc.update("insert into " + SCHEMA + ".audit_events(id,organization_id,entity_type,entity_id,action,occurred_at) "
                + "values(?,?,'HKS_LOT_ASSOCIATION',?,'CREATE',now())", auditId, orgA, id);
        assertThat(count("select count(*) from " + SCHEMA + ".audit_events where id=?", auditId)).isEqualTo(1);
    }

    @AfterAll void cleanDisposableSchema() {
        if (!SCHEMA.matches("hks_lot_assoc_constraints_[a-f0-9]{32}")) throw new IllegalStateException("Unsafe test schema");
        jdbc.execute("DROP SCHEMA IF EXISTS " + SCHEMA + " CASCADE");
    }

    private void insertOrganization(UUID id, String name, String code) {
        jdbc.update("insert into " + SCHEMA + ".organizations(id,name,code,active,created_at,updated_at) "
                + "values(?,?,?,true,now(),now())", id, name, code);
    }

    private void insertHksAccount(UUID id, UUID organizationId) {
        jdbc.update("insert into " + SCHEMA + ".hks_accounts("
                + "id,organization_id,label,credential_ciphertext,credential_nonce,"
                + "credential_format_version,credential_key_version,credentials_updated_at,created_at,updated_at) "
                + "values(?,?,?,?,?,1,1,now(),now(),now())",
                id, organizationId, "Account " + id, new byte[20], new byte[12]);
    }

    private UUID insertKunye(UUID organizationId, UUID accountId, String externalKunyeNo) {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into " + SCHEMA + ".hks_kunyes("
                + "id,organization_id,account_id,external_kunye_no,status,first_observed_at,last_observed_at,created_at,updated_at) "
                + "values(?,?,?,?,'DISCOVERED',now(),now(),now(),now())",
                id, organizationId, accountId, externalKunyeNo);
        return id;
    }

    private UUID insertLot(UUID organizationId, String lotNumber) {
        UUID companyId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        UUID adjustmentId = UUID.randomUUID();
        UUID actorId = UUID.randomUUID();
        jdbc.update("insert into " + SCHEMA + ".companies(id,organization_id,name,active,created_at,updated_at) "
                + "values(?,?,?,true,now(),now())", companyId, organizationId, "Company " + lotNumber);
        jdbc.update("insert into " + SCHEMA + ".branches(id,company_id,name,code,city,active,created_at,updated_at) "
                + "values(?,?,?,?,?,true,now(),now())", branchId, companyId, "Branch " + lotNumber, "BR-" + lotNumber, "Test City");
        jdbc.update("insert into " + SCHEMA + ".products(id,organization_id,code,name,default_unit,active,search_text,created_at,updated_at) "
                + "values(?,?,?,?,?,true,?,now(),now())", productId, organizationId, "PRD-" + lotNumber, "Product " + lotNumber, "KG", "PRODUCT " + lotNumber);
        jdbc.update("insert into " + SCHEMA + ".app_users(id,organization_id,username,password_hash,first_name,last_name,active,security_version,created_at,updated_at) "
                + "values(?,?,?,?,?,?,true,0,now(),now())", actorId, organizationId, "lot-fixture-" + lotNumber, "x", "Lot", "Fixture");
        UUID lotId = UUID.randomUUID();
        // stock_adjustments and lots are governed by the V30 business-number trigger
        // (assign_and_protect_business_number -> next_business_number). That trigger function's
        // body queries "business_number_sequences"/"organizations" unqualified, so it resolves
        // those names against the CALLING SESSION's search_path at execution time - schema-
        // qualifying only the outer insert statement (as done everywhere else in this fixture)
        // does not help, since the pooled connection's search_path is pinned to "public" (see
        // isolated() above). Pointing search_path at this test's isolated schema for the duration
        // of one transaction - exactly the pattern PreHksRemediationPostgresTests.transaction()
        // already uses - makes the trigger resolve against this schema's own tables instead.
        new TransactionTemplate(transactionManager).execute(status -> {
            jdbc.execute("SET LOCAL search_path TO " + SCHEMA);
            jdbc.update("insert into stock_adjustments(id,organization_id,company_id,branch_id,product_id,"
                    + "adjustment_type,quantity,unit,reason,status,created_by_user_id,created_at) "
                    + "values(?,?,?,?,?,'ADJUSTMENT_IN',100.000,'KG','Lot association test fixture','ACTIVE',?,now())",
                    adjustmentId, organizationId, companyId, branchId, productId, actorId);
            jdbc.update("insert into lots(id,organization_id,company_id,branch_id,product_id,"
                    + "origin_type,acquisition_type,stock_adjustment_id,lot_number,received_quantity,unit,received_at,active) "
                    + "values(?,?,?,?,?,'STOCK_ADJUSTMENT','PURCHASE',?,?,100.000,'KG',now(),true)",
                    lotId, organizationId, companyId, branchId, productId, adjustmentId, lotNumber);
            return null;
        });
        return lotId;
    }

    private void insertAssociation(UUID id, UUID organizationId, UUID accountId, UUID kunyeId, UUID lotId,
            String quantity, String unit, String status, UUID correctsId) {
        boolean terminal = !"ACTIVE".equals(status);
        if (terminal) {
            jdbc.update("insert into " + SCHEMA + ".hks_lot_associations("
                    + "id,organization_id,account_id,kunye_id,lot_id,associated_quantity,associated_unit,status,"
                    + "corrects_association_id,released_at,released_by_user_id,release_reason,created_by_user_id,created_at,updated_at) "
                    + "values(?,?,?,?,?,?,?,?,?,now(),?,?,?,now(),now())",
                    id, organizationId, accountId, kunyeId, lotId, new java.math.BigDecimal(quantity), unit, status,
                    correctsId, userA, "Test correction reason", userA);
        } else {
            jdbc.update("insert into " + SCHEMA + ".hks_lot_associations("
                    + "id,organization_id,account_id,kunye_id,lot_id,associated_quantity,associated_unit,status,"
                    + "corrects_association_id,created_by_user_id,created_at,updated_at) "
                    + "values(?,?,?,?,?,?,?,'ACTIVE',?,?,now(),now())",
                    id, organizationId, accountId, kunyeId, lotId, new java.math.BigDecimal(quantity), unit, correctsId, userA);
        }
    }

    private Long count(String sql, Object... args) {
        return jdbc.queryForObject(sql, Long.class, args);
    }
}
