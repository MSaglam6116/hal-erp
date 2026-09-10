package com.halerp.backend.subscriptionorder;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class SubscriptionOrderMigrationPostgresTests {
    @Autowired DataSource dataSource;

    @Test
    void cleanV35InstallContainsPaymentAndOrderWorkflowSchemaAndIsRepeatable() throws Exception {
        inDisposableSchema("subscription_order_v35_clean_", schema -> {
            Flyway flyway = flyway(schema, "35");

            assertThat(flyway.migrate().migrationsExecuted).isPositive();

            try (Connection connection = connection(schema); Statement sql = connection.createStatement()) {
                assertThat(singleInt(sql, """
                        select count(*) from information_schema.tables
                        where table_schema=current_schema()
                          and table_name in ('platform_payment_settings','subscription_orders')
                        """)).isEqualTo(2);
                assertThat(singleInt(sql, """
                        select count(*) from information_schema.columns
                        where table_schema=current_schema() and table_name='subscription_orders'
                          and column_name in ('order_reference','duration_value_snapshot','duration_unit_snapshot',
                                              'net_amount_snapshot','payment_iban_snapshot','receipt_storage_key')
                        """)).isEqualTo(6);
                assertThat(singleInt(sql, """
                        select count(*) from pg_indexes
                        where schemaname=current_schema() and indexname='uk_subscription_order_open_organization'
                        """)).isEqualTo(1);
            }

            assertThat(flyway.info().current().getVersion().getVersion()).isEqualTo("35");
            assertThat(flyway.migrate().migrationsExecuted).isZero();
        });
    }

    @Test
    void cleanV38InstallContainsHardenedPaymentWorkflowAndDefaultCatalogSeedAndIsRepeatable() throws Exception {
        inDisposableSchema("subscription_order_v36_clean_", schema -> {
            Flyway flyway = flyway(schema, null);

            assertThat(flyway.migrate().migrationsExecuted).isPositive();

            try (Connection connection = connection(schema); Statement sql = connection.createStatement()) {
                assertThat(singleInt(sql, """
                        select count(*) from information_schema.tables
                        where table_schema=current_schema()
                          and table_name in ('platform_payment_settings','subscription_orders')
                        """)).isEqualTo(2);
                assertThat(singleInt(sql, """
                        select count(*) from information_schema.columns
                        where table_schema=current_schema() and table_name='subscription_orders'
                          and column_name in ('order_reference','duration_value_snapshot','duration_unit_snapshot',
                                              'net_amount_snapshot','payment_iban_snapshot','receipt_storage_key','receipt_sha256')
                        """)).isEqualTo(7);
                assertThat(singleInt(sql, "select count(*) from official_product_variants")).isEqualTo(281);
                assertThat(singleInt(sql, """
                        select count(*) from pg_constraint
                        where connamespace=current_schema()::regnamespace
                          and conname in ('fk_subscription_order_creator_scope','fk_subscription_order_approved_scope')
                        """)).isEqualTo(2);
                assertThat(singleInt(sql, """
                        select count(*) from information_schema.triggers
                        where trigger_schema=current_schema() and trigger_name='trg_subscription_order_snapshot_guard'
                        """)).isEqualTo(1);
                assertThat(singleInt(sql, "select count(*) from products")).isZero();
                assertThat(singleInt(sql, """
                        select count(*) from pg_indexes
                        where schemaname=current_schema() and indexname='uk_subscription_order_open_organization'
                        """)).isEqualTo(1);
            }

            assertThat(flyway.info().current().getVersion().getVersion()).isEqualTo("38");
            assertThat(flyway.migrate().migrationsExecuted).isZero();
        });
    }

    @Test
    void v34UpgradePreservesLinkedAndCustomRowsAndMaterializesAllVariantsPerTenant() throws Exception {
        inDisposableSchema("subscription_order_v34_", schema -> {
            flyway(schema, "34").migrate();
            UUID tenantA = UUID.randomUUID();
            UUID tenantB = UUID.randomUUID();
            UUID linkedProductId = UUID.randomUUID();
            UUID customCollisionId = UUID.randomUUID();
            Variant linked;
            Variant collision;

            try (Connection connection = connection(schema); Statement sql = connection.createStatement()) {
                List<Variant> variants = new ArrayList<>();
                try (ResultSet rows = sql.executeQuery("""
                        select id,source_key,notification_unit
                        from official_product_variants order by source_key limit 2
                        """)) {
                    while (rows.next()) {
                        variants.add(new Variant(rows.getObject(1, UUID.class), rows.getString(2), rows.getString(3)));
                    }
                }
                assertThat(variants).hasSize(2);
                linked = variants.get(0);
                collision = variants.get(1);
                insertOrganization(connection, tenantA, "UPGRADE-A");
                insertOrganization(connection, tenantB, "UPGRADE-B");
                insertProduct(connection, linkedProductId, tenantA, "KEEP-LINKED", "Tenant inactive name",
                        unit(linked.notificationUnit()), false, linked.id());
                insertProduct(connection, customCollisionId, tenantA, baseCode(collision.sourceKey()),
                        "Custom collision", "BAG", true, null);
            }

            Flyway upgraded = flyway(schema, null);
            assertThat(upgraded.migrate().migrationsExecuted).isEqualTo(4);

            try (Connection connection = connection(schema)) {
                assertThat(count(connection, "select count(*) from products where organization_id=? and official_variant_id is not null", tenantA))
                        .isEqualTo(281);
                assertThat(count(connection, "select count(*) from products where organization_id=? and official_variant_id is not null", tenantB))
                        .isEqualTo(281);
                assertThat(count(connection, "select count(*) from products where organization_id=?", tenantA)).isEqualTo(282);
                assertThat(count(connection, "select count(*) from products where organization_id=?", tenantB)).isEqualTo(281);
                assertThat(count(connection, """
                        select count(*) from products a join products b on b.id=a.id
                        where a.organization_id=? and b.organization_id=?
                        """, tenantA, tenantB)).isZero();

                try (PreparedStatement row = connection.prepareStatement("""
                        select code,name,default_unit,active,official_variant_id
                        from products where id=?
                        """)) {
                    row.setObject(1, linkedProductId);
                    try (ResultSet result = row.executeQuery()) {
                        assertThat(result.next()).isTrue();
                        assertThat(result.getString("code")).isEqualTo("KEEP-LINKED");
                        assertThat(result.getString("name")).isEqualTo("Tenant inactive name");
                        assertThat(result.getString("default_unit")).isEqualTo(unit(linked.notificationUnit()));
                        assertThat(result.getBoolean("active")).isFalse();
                        assertThat(result.getObject("official_variant_id", UUID.class)).isEqualTo(linked.id());
                    }
                }
                try (PreparedStatement row = connection.prepareStatement("""
                        select id,code,active from products
                        where organization_id=? and official_variant_id=?
                        """)) {
                    row.setObject(1, tenantA);
                    row.setObject(2, collision.id());
                    try (ResultSet result = row.executeQuery()) {
                        assertThat(result.next()).isTrue();
                        assertThat(result.getObject("id", UUID.class)).isNotEqualTo(customCollisionId);
                        assertThat(result.getString("code")).isEqualTo(baseCode(collision.sourceKey()) + "-1");
                        assertThat(result.getBoolean("active")).isTrue();
                    }
                }
                try (PreparedStatement custom = connection.prepareStatement("""
                        select official_variant_id,name,active from products where id=?
                        """)) {
                    custom.setObject(1, customCollisionId);
                    try (ResultSet result = custom.executeQuery()) {
                        assertThat(result.next()).isTrue();
                        assertThat(result.getObject("official_variant_id")).isNull();
                        assertThat(result.getString("name")).isEqualTo("Custom collision");
                        assertThat(result.getBoolean("active")).isTrue();
                    }
                }
            }

            assertThat(upgraded.info().current().getVersion().getVersion()).isEqualTo("38");
            assertThat(upgraded.migrate().migrationsExecuted).isZero();
        });
    }

    private Connection connection(String schema) throws Exception {
        Connection connection = dataSource.getConnection();
        connection.setSchema(schema);
        return connection;
    }

    private static void insertOrganization(Connection connection, UUID id, String code) throws Exception {
        try (PreparedStatement insert = connection.prepareStatement("""
                insert into organizations(id,name,code,active,created_at,updated_at)
                values(?,?,?,true,?,?)
                """)) {
            insert.setObject(1, id);
            insert.setString(2, "Existing " + code);
            insert.setString(3, code);
            insert.setTimestamp(4, Timestamp.from(Instant.parse("2024-01-01T00:00:00Z")));
            insert.setTimestamp(5, Timestamp.from(Instant.parse("2024-01-02T00:00:00Z")));
            insert.executeUpdate();
        }
    }

    private static void insertProduct(Connection connection, UUID id, UUID organizationId, String code, String name,
                                      String unit, boolean active, UUID officialVariantId) throws Exception {
        try (PreparedStatement insert = connection.prepareStatement("""
                insert into products(id,organization_id,code,name,default_unit,active,search_text,
                                     official_variant_id,created_at,updated_at)
                values(?,?,?,?,?,?,?,?,?,?)
                """)) {
            insert.setObject(1, id);
            insert.setObject(2, organizationId);
            insert.setString(3, code);
            insert.setString(4, name);
            insert.setString(5, unit);
            insert.setBoolean(6, active);
            insert.setString(7, code + " " + name);
            insert.setObject(8, officialVariantId);
            insert.setTimestamp(9, Timestamp.from(Instant.parse("2024-02-01T00:00:00Z")));
            insert.setTimestamp(10, Timestamp.from(Instant.parse("2024-02-02T00:00:00Z")));
            insert.executeUpdate();
        }
    }

    private static int singleInt(Statement sql, String query) throws Exception {
        try (ResultSet result = sql.executeQuery(query)) {
            assertThat(result.next()).isTrue();
            return result.getInt(1);
        }
    }

    private static int count(Connection connection, String query, UUID... ids) throws Exception {
        try (PreparedStatement statement = connection.prepareStatement(query)) {
            for (int index = 0; index < ids.length; index++) statement.setObject(index + 1, ids[index]);
            try (ResultSet result = statement.executeQuery()) {
                assertThat(result.next()).isTrue();
                return result.getInt(1);
            }
        }
    }

    private Flyway flyway(String schema, String target) {
        var configuration = Flyway.configure().dataSource(dataSource).schemas(schema).defaultSchema(schema);
        return (target == null ? configuration : configuration.target(target)).load();
    }

    private void inDisposableSchema(String prefix, Scenario scenario) throws Exception {
        String schema = prefix + UUID.randomUUID().toString().replace("-", "");
        String expected = prefix + "[a-f0-9]{32}";
        assertThat(schema).matches(expected);
        try {
            scenario.run(schema);
        } finally {
            if (!schema.matches(expected)) throw new IllegalStateException("Unsafe disposable schema: " + schema);
            try (Connection connection = dataSource.getConnection(); Statement sql = connection.createStatement()) {
                connection.setSchema("public");
                sql.execute("DROP SCHEMA IF EXISTS " + schema + " CASCADE");
            }
        }
    }

    private static String baseCode(String sourceKey) {
        return sourceKey.replace("HKS_TEBLIG:", "TBL-").replace(':', '-');
    }

    private static String unit(String notificationUnit) {
        return switch (notificationUnit) {
            case "Kg" -> "KG";
            case "Adet" -> "PIECE";
            case "Bağ" -> "BUNCH";
            default -> throw new IllegalArgumentException(notificationUnit);
        };
    }

    private record Variant(UUID id, String sourceKey, String notificationUnit) {}
    private interface Scenario { void run(String schema) throws Exception; }
}
