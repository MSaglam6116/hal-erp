package com.halerp.backend.hks;

import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import javax.sql.DataSource;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

/**
 * Exercises the V44 hks_kunyes schema directly over JDBC: composite tenant foreign keys, the
 * (organization, account, external_kunye_no) uniqueness constraint, the self-reference check, and
 * that the widened audit_events entity_type CHECK now accepts HKS_KUNYE. Complements
 * {@link HksPhase4SchemaValidationTests}, which only proves Hibernate ddl-auto=validate accepts
 * the fresh schema; this proves Postgres actually enforces the constraints it declares.
 */
@SpringBootTest
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class HksKunyeConstraintPostgresTests {
    private static final String SCHEMA = "hks_kunye_constraints_" + UUID.randomUUID().toString().replace("-", "");
    @Autowired DataSource dataSource;
    @Autowired JdbcTemplate jdbc;

    private UUID orgA;
    private UUID orgB;
    private UUID accountA;
    private UUID accountBOtherOrg;
    private UUID userA;
    private UUID observationA;

    @DynamicPropertySource static void isolated(DynamicPropertyRegistry properties) {
        properties.add("spring.flyway.schemas", () -> SCHEMA);
        properties.add("spring.flyway.default-schema", () -> SCHEMA);
        properties.add("spring.jpa.properties.hibernate.default_schema", () -> SCHEMA);
        properties.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        properties.add("spring.datasource.hikari.connection-init-sql", () -> "SET search_path TO public");
    }

    @BeforeAll void seedTenants() {
        orgA = UUID.randomUUID();
        orgB = UUID.randomUUID();
        insertOrganization(orgA, "Kunye Org A", "KUNYEORGA");
        insertOrganization(orgB, "Kunye Org B", "KUNYEORGB");
        accountA = UUID.randomUUID();
        accountBOtherOrg = UUID.randomUUID();
        insertHksAccount(accountA, orgA);
        insertHksAccount(accountBOtherOrg, orgB);
        userA = UUID.randomUUID();
        jdbc.update("insert into " + SCHEMA + ".app_users(id,organization_id,username,password_hash,first_name,last_name,active,security_version,created_at,updated_at) "
                + "values(?,?,?,?,?,?,true,0,now(),now())", userA, orgA, "kunye-test-user", "x", "Kunye", "Tester");
        observationA = UUID.randomUUID();
        jdbc.update("insert into " + SCHEMA + ".hks_incoming_observations("
                + "id,organization_id,account_id,source_operation,correlation_key,content_hash,observation_sequence,observed_at,imported_by_user_id) "
                + "values(?,?,?,'URUNLER','corr-key-1',?,1,now(),?)",
                observationA, orgA, accountA, "0".repeat(64), userA);
    }

    @Test void rejectsKunyeWhoseAccountBelongsToAnotherOrganization() {
        UUID id = UUID.randomUUID();
        assertThatThrownBy(() -> insertKunye(id, orgA, accountBOtherOrg, "K-CROSS-TENANT", "DISCOVERED", null))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(count("select count(*) from " + SCHEMA + ".hks_kunyes where id=?", id)).isZero();
    }

    @Test void enforcesUniqueExternalKunyeNoPerOrganizationAndAccount() {
        UUID first = UUID.randomUUID();
        insertKunye(first, orgA, accountA, "K-DUP-1", "DISCOVERED", null);
        UUID duplicate = UUID.randomUUID();
        assertThatThrownBy(() -> insertKunye(duplicate, orgA, accountA, "K-DUP-1", "DISCOVERED", null))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(count("select count(*) from " + SCHEMA + ".hks_kunyes where organization_id=? and account_id=? and external_kunye_no='K-DUP-1'",
                orgA, accountA)).isEqualTo(1);
    }

    @Test void rejectsDirectSelfReference() {
        UUID id = UUID.randomUUID();
        assertThatThrownBy(() -> insertKunye(id, orgA, accountA, "K-SELF-REF", "DISCOVERED", id))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(count("select count(*) from " + SCHEMA + ".hks_kunyes where id=?", id)).isZero();
    }

    @Test void rejectsDiscoveryObservationLinkedThroughAMismatchedTenant() {
        // accountBOtherOrg genuinely belongs to orgB, so this isolates the observation-tenant FK
        // (observationA belongs to orgA/accountA) rather than re-triggering the account-tenant FK.
        UUID id = UUID.randomUUID();
        assertThatThrownBy(() -> insertKunye(id, orgB, accountBOtherOrg, "K-OBS-MISMATCH", "DISCOVERED", null, observationA))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(count("select count(*) from " + SCHEMA + ".hks_kunyes where id=?", id)).isZero();
    }

    @Test void acceptsDiscoveryObservationLinkedThroughTheSameAccount() {
        UUID id = UUID.randomUUID();
        insertKunye(id, orgA, accountA, "K-OBS-MATCH", "DISCOVERED", null, observationA);
        assertThat(count("select count(*) from " + SCHEMA + ".hks_kunyes where id=? and discovery_observation_id=?",
                id, observationA)).isEqualTo(1);
    }

    @Test void rejectsInvalidStatusValue() {
        UUID id = UUID.randomUUID();
        assertThatThrownBy(() -> insertKunye(id, orgA, accountA, "K-BAD-STATUS", "REMOTELY_CANCELLED", null))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test void validRowRoundTripsAndAuditEventsAcceptHksKunyeEntityType() {
        UUID id = UUID.randomUUID();
        insertKunye(id, orgA, accountA, "K-VALID", "DISCOVERED", null);
        assertThat(count("select count(*) from " + SCHEMA + ".hks_kunyes where id=? and status='DISCOVERED'", id)).isEqualTo(1);

        UUID auditId = UUID.randomUUID();
        jdbc.update("insert into " + SCHEMA + ".audit_events(id,organization_id,entity_type,entity_id,action,occurred_at) "
                + "values(?,?,'HKS_KUNYE',?,'CREATE',now())", auditId, orgA, id);
        assertThat(count("select count(*) from " + SCHEMA + ".audit_events where id=?", auditId)).isEqualTo(1);
    }

    @AfterAll void cleanDisposableSchema() {
        if (!SCHEMA.matches("hks_kunye_constraints_[a-f0-9]{32}")) throw new IllegalStateException("Unsafe test schema");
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

    private void insertKunye(UUID id, UUID organizationId, UUID accountId, String externalKunyeNo,
            String status, UUID referenceKunyeId) {
        insertKunye(id, organizationId, accountId, externalKunyeNo, status, referenceKunyeId, null);
    }

    private void insertKunye(UUID id, UUID organizationId, UUID accountId, String externalKunyeNo,
            String status, UUID referenceKunyeId, UUID discoveryObservationId) {
        jdbc.update("insert into " + SCHEMA + ".hks_kunyes("
                + "id,organization_id,account_id,external_kunye_no,status,reference_kunye_id,discovery_observation_id,"
                + "first_observed_at,last_observed_at,created_at,updated_at) "
                + "values(?,?,?,?,?,?,?,now(),now(),now(),now())",
                id, organizationId, accountId, externalKunyeNo, status, referenceKunyeId, discoveryObservationId);
    }

    private Long count(String sql, Object... args) {
        return jdbc.queryForObject(sql, Long.class, args);
    }
}
