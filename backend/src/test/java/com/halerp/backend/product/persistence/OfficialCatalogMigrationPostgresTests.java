package com.halerp.backend.product.persistence;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.sql.*;
import java.util.*;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest
class OfficialCatalogMigrationPostgresTests {
    @Autowired DataSource dataSource;

    @Test void cleanDatabaseContainsEveryExtractedRowAndRepeatSeedIsIdempotent() throws Exception {
        inSchema(schema -> {
            Flyway flyway=flyway(schema,null);
            flyway.migrate();
            try (Connection connection=dataSource.getConnection()) {
                connection.setSchema(schema);
                assertSnapshot(connection);
                for (int retry=0; retry<2; retry++) ScriptUtils.executeSqlScript(connection,
                        new ClassPathResource("db/migration/V33__seed_official_teblig_catalog.sql"));
                assertSnapshot(connection);
            }
            assertThat(flyway.migrate().migrationsExecuted).isZero();
        });
    }

    @Test void upgradePreservesExistingCustomIdentityCodesUnitsStateAndTimestamps() throws Exception {
        inSchema(schema -> {
            flyway(schema,"31").migrate();
            UUID org=UUID.randomUUID(),product=UUID.randomUUID();
            String before;
            String projection="select id,organization_id,code,name,default_unit,active,search_text,created_at,updated_at from products where id='"+product+"'";
            try (Connection connection=dataSource.getConnection(); Statement sql=connection.createStatement()) {
                connection.setSchema(schema);
                sql.executeUpdate("insert into organizations(id,name,code,active,created_at,updated_at) values('"+org+"','Existing tenant','EXISTING',true,'2020-01-01','2020-01-01')");
                sql.executeUpdate("insert into products(id,organization_id,code,name,default_unit,active,search_text,created_at,updated_at) values('"+product+"','"+org+"','TBL-P034-V001','Domates','BAG',false,'DOMATES','2020-01-01','2020-01-02')");
                before=rows(sql,projection).toString();
            }
            flyway(schema,null).migrate();
            try (Connection connection=dataSource.getConnection(); Statement sql=connection.createStatement()) {
                connection.setSchema(schema);
                assertSnapshot(connection);
                assertThat(rows(sql,projection).toString()).isEqualTo(before);
                assertThat(rows(sql,"select count(*) from products where official_variant_id is not null")).containsExactly(List.of("281"));
                assertThat(rows(sql,"select count(*) from official_product_variants v cross join organizations o where o.code='EXISTING'")).containsExactly(List.of("281"));
            }
        });
    }

    @Test void reviewedSourcePdfAndManifestArePinned() throws Exception {
        byte[] pdf=Files.readAllBytes(Path.of("../docs/product-catalog/official/teblig-appendix.pdf"));
        assertThat(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(pdf)))
                .isEqualTo("2d7b56f48f584569b86e91ba98f4d6230ea97ddfcd7ed7b886704d0b7f568afb");
        assertThat(Files.readString(Path.of("../docs/product-catalog/official/source.json")))
                .contains("\"products\": 170","\"variants\": 281","\"Bağ\": 13");
    }

    private void assertSnapshot(Connection connection) throws Exception {
        List<List<String>> expected=Files.readAllLines(Path.of("../docs/product-catalog/official/official-catalog.csv"),StandardCharsets.UTF_8)
                .stream().skip(1).map(line -> Arrays.stream(line.split(",(?=(?:[^\"]*\"[^\"]*\")*[^\"]*$)",-1))
                        .map(field -> field.startsWith("\"")?field.substring(1,field.length()-1).replace("\"\"","\""):field).toList()).toList();
        assertThat(expected).hasSize(281);
        try (Statement sql=connection.createStatement()) {
            assertThat(rows(sql,"""
                select p.source_key,p.id,p.name,v.source_key,v.id,v.name,v.notification_unit,v.source_page,v.source_row
                from official_products p join official_product_variants v on v.product_id=p.id order by v.source_key
                """)).containsExactlyElementsOf(expected);
            assertThat(rows(sql,"select count(*) from official_products where active and source='HKS_TEBLIG'"))
                    .containsExactly(List.of("170"));
            assertThat(rows(sql,"select notification_unit,count(*) from official_product_variants group by notification_unit order by notification_unit"))
                    .containsExactly(List.of("Adet","16"),List.of("Bağ","13"),List.of("Kg","252"));
            assertThat(rows(sql,"select count(*) from information_schema.columns where table_schema=current_schema() and table_name in ('official_products','official_product_variants') and column_name like 'hks_%'"))
                    .containsExactly(List.of("0")); // No speculative service identifiers exist in this phase.
        }
    }

    private static List<List<String>> rows(Statement sql,String query) throws SQLException {
        List<List<String>> result=new ArrayList<>();
        try (ResultSet rs=sql.executeQuery(query)) {
            while(rs.next()) { List<String> row=new ArrayList<>(); for(int i=1;i<=rs.getMetaData().getColumnCount();i++) row.add(rs.getString(i)); result.add(row); }
        }
        return result;
    }
    private Flyway flyway(String schema,String target) {
        var configuration=Flyway.configure().dataSource(dataSource).schemas(schema).defaultSchema(schema);
        return (target==null?configuration:configuration.target(target)).load();
    }
    private void inSchema(Scenario scenario) throws Exception {
        String schema="official_fixture_"+UUID.randomUUID().toString().replace("-","");
        try { scenario.run(schema); }
        finally {
            if(!schema.matches("official_fixture_[a-f0-9]{32}")) throw new IllegalStateException("Unsafe fixture schema");
            try(Connection c=dataSource.getConnection();Statement s=c.createStatement()) { s.execute("DROP SCHEMA IF EXISTS "+schema+" CASCADE"); }
        }
    }
    private interface Scenario { void run(String schema) throws Exception; }
}
