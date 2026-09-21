package com.halerp.backend.businessnumber;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import javax.sql.DataSource;
import java.sql.*;
import java.util.UUID;
import static org.assertj.core.api.Assertions.*;

/** Cash/bank accounts are numbered by the database (KSA-000001) unless a code is supplied on purpose. */
@SpringBootTest
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class TreasuryAccountNumberingPostgresTests {
    @Autowired DataSource dataSource;
    private final String schema = "numbering_test_" + UUID.randomUUID().toString().replace("-", "");

    @BeforeAll void prepare() {
        Flyway.configure().dataSource(dataSource).schemas(schema).defaultSchema(schema).load().migrate();
    }

    @AfterAll void cleanup() throws Exception {
        if (!schema.matches("numbering_test_[a-f0-9]{32}")) throw new IllegalStateException("Unsafe disposable schema");
        try (Connection c = dataSource.getConnection(); Statement s = c.createStatement()) { s.execute("DROP SCHEMA IF EXISTS " + schema + " CASCADE"); }
    }

    @Test void accountsWithoutACodeAreNumberedPerOrganizationAndSuppliedCodesAreKept() throws Exception {
        UUID first = organization(), second = organization();
        assertThat(account(first, null)).isEqualTo("KSA-000001");
        assertThat(account(first, null)).isEqualTo("KSA-000002");
        assertThat(account(second, null)).as("the counter belongs to the organization").isEqualTo("KSA-000001");
        assertThat(account(first, "ZIRAAT-TRY")).as("an explicit code is kept as given").isEqualTo("ZIRAAT-TRY");
        assertThat(account(first, "KSA-000010")).isEqualTo("KSA-000010");
        assertThat(account(first, null)).as("an explicit number moves the counter past it").isEqualTo("KSA-000011");
        assertThat(account(first, "  ")).as("a blank code counts as missing").isEqualTo("KSA-000012");
    }

    @Test void theAssignedCodeCannotBeChangedLater() throws Exception {
        UUID organization = organization();
        account(organization, null);
        try (Connection c = connection()) {
            assertThatThrownBy(() -> update(c, "update treasury_accounts set code='CHANGED' where organization_id=?", organization))
                    .isInstanceOf(SQLException.class).satisfies(e -> assertThat(((SQLException) e).getSQLState()).isEqualTo("23514"));
            c.rollback();
        }
    }

    private UUID organization() throws Exception {
        UUID id = UUID.randomUUID();
        try (Connection c = connection()) {
            update(c, "insert into organizations(id,name,code,active,created_at,updated_at) values(?,'Treasury numbering',?,true,now(),now())", id, "TRN-" + id);
            c.commit();
        }
        return id;
    }

    private String account(UUID organization, String code) throws Exception {
        try (Connection c = connection(); PreparedStatement statement = c.prepareStatement(
                "insert into treasury_accounts(id,organization_id,code,name,account_type,active,created_at,updated_at) values(?,?,?,'Kasa','CASH',true,now(),now()) returning code")) {
            statement.setObject(1, UUID.randomUUID()); statement.setObject(2, organization); statement.setString(3, code);
            try (ResultSet result = statement.executeQuery()) { result.next(); String assigned = result.getString(1); c.commit(); return assigned; }
        }
    }

    private Connection connection() throws SQLException {
        Connection c = dataSource.getConnection(); c.setAutoCommit(false);
        try (Statement s = c.createStatement()) { s.execute("SET LOCAL search_path TO " + schema); }
        return c;
    }

    private static void update(Connection c, String sql, Object... values) throws SQLException {
        try (PreparedStatement statement = c.prepareStatement(sql)) {
            for (int i = 0; i < values.length; i++) statement.setObject(i + 1, values[i]);
            statement.executeUpdate();
        }
    }
}
