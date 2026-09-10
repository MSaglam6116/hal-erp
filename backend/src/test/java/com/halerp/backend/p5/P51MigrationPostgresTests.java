package com.halerp.backend.p5;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import javax.sql.DataSource;
import java.sql.*;
import java.util.UUID;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest
class P51MigrationPostgresTests {
    @Autowired DataSource dataSource;

    @Test void v28PreservesLegacyCodesPerpetualDatesAndUnknownCommercialTerms() throws Exception {
        String schema = "p51_migration_" + UUID.randomUUID().toString().replace("-", "");
        assertThat(schema).matches("p51_migration_[a-f0-9]{32}");
        try {
            Flyway.configure().dataSource(dataSource).schemas(schema).defaultSchema(schema).target("27").load().migrate();
            try (Connection connection = dataSource.getConnection()) {
                connection.setSchema(schema);
                for (String code : new String[]{"STANDARD", "PRO", "ENTERPRISE", "CUSTOM-LEGACY"}) {
                    UUID id = UUID.randomUUID();
                    try (PreparedStatement insert = connection.prepareStatement("insert into organizations(id,name,code,active,created_at,updated_at) values(?,?,?,true,'2025-01-01','2025-01-01')")) {
                        insert.setObject(1, id); insert.setString(2, code); insert.setString(3, code); insert.executeUpdate();
                    }
                    try (PreparedStatement insert = connection.prepareStatement("insert into organization_subscriptions(id,organization_id,status,plan_code,starts_at,ends_at,created_at,updated_at) values(?,?,'ACTIVE',?,'2025-01-01',null,'2025-01-02','2025-01-02')")) {
                        insert.setObject(1, UUID.randomUUID()); insert.setObject(2, id); insert.setString(3, code); insert.executeUpdate();
                    }
                }
            }
            Flyway.configure().dataSource(dataSource).schemas(schema).defaultSchema(schema).load().migrate();
            try (Connection connection = dataSource.getConnection(); Statement query = connection.createStatement()) {
                connection.setSchema(schema);
                try (ResultSet rows = query.executeQuery("select count(*) from organization_subscriptions s join platform_products p on p.id=s.product_id where p.sku=s.plan_code and s.product_sku_snapshot=s.plan_code and s.product_name_snapshot=s.plan_code and s.ends_at is null and s.agreed_net_amount is null and s.agreed_vat_rate is null and s.currency is null and s.product_duration_value_snapshot is null and s.product_duration_unit_snapshot is null and p.status='INACTIVE'")) {
                    rows.next(); assertThat(rows.getInt(1)).isEqualTo(4);
                }
                try (ResultSet rows = query.executeQuery("select count(*) from platform_product_prices")) { rows.next(); assertThat(rows.getInt(1)).isZero(); }
                try (ResultSet rows = query.executeQuery("select count(*) from subscription_events where event_type='MIGRATED'")) { rows.next(); assertThat(rows.getInt(1)).isEqualTo(4); }
                query.executeUpdate("update platform_products set name='Updated catalog name'");
                try (ResultSet rows = query.executeQuery("select count(*) from organization_subscriptions where product_name_snapshot=plan_code")) { rows.next(); assertThat(rows.getInt(1)).isEqualTo(4); }
            }
        } finally {
            // Only this test's freshly generated schema is disposable; never public or an operator-configured schema.
            if (!schema.matches("p51_migration_[a-f0-9]{32}")) throw new IllegalStateException("Unsafe fixture schema");
            try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
                connection.setSchema("public"); statement.execute("DROP SCHEMA IF EXISTS " + schema + " CASCADE");
            }
        }
    }
}
