package com.halerp.backend.releasereadiness;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.PostgreSQLContainer;
import java.net.URI;
import java.sql.*;
import java.util.UUID;
import static org.assertj.core.api.Assertions.*;

/** No Spring/default datasource: every connection derives exclusively from this owned container. */
class IndependentV60MigrationPostgresTests {
    @Test void rawV60DumpRestorePreservesSchemaProductAndFingerprint() throws Exception {
        String name="independent_v60_restore_"+UUID.randomUUID().toString().replace("-","");
        try(var database=new PostgreSQLContainer<>("postgres:17-alpine").withDatabaseName(name).withReuse(false)) {
            database.start();assertThat(database.isRunning()).isTrue();assertThat(database.getContainerId()).isNotBlank();
            URI uri=URI.create(database.getJdbcUrl().substring("jdbc:".length()));
            assertThat(uri.getHost()).isEqualTo(database.getHost());assertThat(uri.getPort()).isEqualTo(database.getMappedPort(5432));
            assertThat(uri.getPath()).isEqualTo("/"+name);
            var flyway=Flyway.configure().dataSource(database.getJdbcUrl(),database.getUsername(),database.getPassword())
                    .locations("classpath:db/migration").cleanDisabled(true).validateOnMigrate(true).target("60").load();
            flyway.migrate();UUID organization=UUID.randomUUID(),product=UUID.randomUUID();
            String fingerprint;
            try(var connection=DriverManager.getConnection(database.getJdbcUrl(),database.getUsername(),database.getPassword())) {
                execute(connection,"insert into organizations(id,name,code,active,created_at,updated_at) values(?,'Synthetic restore',?,true,now(),now())",organization,"SYN-"+organization);
                execute(connection,"insert into products(id,organization_id,code,name,default_unit,active,created_at,updated_at,search_text,default_vat_rate) values(?,?,'RESTORE','Synthetic restore product','KG',true,now(),now(),'SYNTHETIC',1.00)",product,organization);
                fingerprint=value(connection,"select md5(string_agg(concat_ws('|',id,organization_id,code,name,default_vat_rate),'|' order by id)) from products");
            }
            String archive="/tmp/independent-v60.dump";
            tool(database,"pg_dump","--username="+database.getUsername(),"--dbname="+name,"--format=custom","--no-password","--file="+archive);
            assertThat(tool(database,"pg_restore","--list",archive)).contains("products","flyway_schema_history");
            String hash=tool(database,"sha256sum",archive).split("\\s+")[0];assertThat(hash).matches("[a-f0-9]{64}");
            try(var connection=DriverManager.getConnection(database.getJdbcUrl(),database.getUsername(),database.getPassword())) {
                execute(connection,"update products set name='Synthetic mutation',default_vat_rate=20.00 where id=?",product);
            }
            // Replacement is confined to the exact freshly owned container database.
            assertThat(name).isEqualTo(database.getDatabaseName()).matches("independent_v60_restore_[a-f0-9]{32}");
            tool(database,"dropdb","--username="+database.getUsername(),"--force","--no-password",name);
            tool(database,"createdb","--username="+database.getUsername(),"--no-password",name);
            tool(database,"pg_restore","--username="+database.getUsername(),"--dbname="+name,"--no-password","--exit-on-error","--no-owner","--no-privileges",archive);
            flyway.validate();assertThat(flyway.info().current().getVersion().getVersion()).isEqualTo("60");
            try(var connection=DriverManager.getConnection(database.getJdbcUrl(),database.getUsername(),database.getPassword())) {
                assertThat(value(connection,"select md5(string_agg(concat_ws('|',id,organization_id,code,name,default_vat_rate),'|' order by id)) from products")).isEqualTo(fingerprint);
                assertThat(value(connection,"select default_vat_rate::text from products where code='RESTORE'")).isEqualTo("1.00");
                assertThatThrownBy(()->execute(connection,"update products set default_vat_rate=100.01 where id=?",product)).isInstanceOf(SQLException.class);
            }
            assertThat(tool(database,"sha256sum",archive).split("\\s+")[0]).isEqualTo(hash);
        }
    }
    private static String tool(PostgreSQLContainer<?> database,String... arguments) throws Exception {
        var result=database.execInContainer(arguments);assertThat(result.getExitCode()).as("container-local %s",arguments[0]).isZero();return result.getStdout();
    }
    @Test void populatedV59UpgradeDefaultsBoundsAndRepeatValidation() throws Exception {
        try (var database = new PostgreSQLContainer<>("postgres:17-alpine")
                .withDatabaseName("independent_v60_"+UUID.randomUUID().toString().replace("-",""))) {
            database.start();
            assertThat(database.isRunning()).isTrue();
            assertThat(database.getContainerId()).isNotBlank();
            URI uri=URI.create(database.getJdbcUrl().substring("jdbc:".length()));
            assertThat(uri.getHost()).isEqualTo(database.getHost());
            assertThat(uri.getPort()).isEqualTo(database.getMappedPort(5432));
            assertThat(uri.getPath()).isEqualTo("/"+database.getDatabaseName());
            var configuration=Flyway.configure().dataSource(database.getJdbcUrl(),database.getUsername(),database.getPassword())
                    .locations("classpath:db/migration").cleanDisabled(true).validateOnMigrate(true);
            configuration.target("59").load().migrate();
            UUID organization=UUID.randomUUID(), product=UUID.randomUUID();
            try(var connection=DriverManager.getConnection(database.getJdbcUrl(),database.getUsername(),database.getPassword())) {
                execute(connection,"insert into organizations(id,name,code,active,created_at,updated_at) values(?,'Synthetic audit',?,true,now(),now())",organization,"SYN-"+organization);
                execute(connection,"insert into products(id,organization_id,code,name,default_unit,active,created_at,updated_at,search_text) values(?,?,'BEFORE','Synthetic existing product','KG',true,now(),now(),'SYNTHETIC')",product,organization);
                var current=Flyway.configure().dataSource(database.getJdbcUrl(),database.getUsername(),database.getPassword())
                        .locations("classpath:db/migration").cleanDisabled(true).validateOnMigrate(true).target("60").load();
                assertThat(current.migrate().migrationsExecuted).isEqualTo(1);
                assertThat(current.info().current().getVersion().getVersion()).isEqualTo("60");
                assertThat(value(connection,"select default_vat_rate::text from products where code='BEFORE'")).isEqualTo("20.00");
                UUID newProduct=UUID.randomUUID();
                execute(connection,"insert into products(id,organization_id,code,name,default_unit,active,created_at,updated_at,search_text) values(?,?,'AFTER','Synthetic new product','KG',true,now(),now(),'SYNTHETIC')",newProduct,organization);
                assertThat(value(connection,"select default_vat_rate::text from products where code='AFTER'")).isEqualTo("20.00");
                for(String rate:new String[]{"0.00","1.00","10.00","100.00"}) {
                    execute(connection,"update products set default_vat_rate=?::numeric where id=?",rate,product);
                    assertThat(value(connection,"select default_vat_rate::text from products where code='BEFORE'")).isEqualTo(rate);
                }
                for(String rate:new String[]{"-0.01","100.01"})
                    assertThatThrownBy(()->execute(connection,"update products set default_vat_rate=?::numeric where id=?",rate,product))
                            .isInstanceOf(SQLException.class).satisfies(error->assertThat(((SQLException)error).getSQLState()).isEqualTo("23514"));
                assertThatThrownBy(()->execute(connection,"update products set default_vat_rate=null where id=?",product))
                        .isInstanceOf(SQLException.class).satisfies(error->assertThat(((SQLException)error).getSQLState()).isEqualTo("23502"));
                assertThat(value(connection,"select count(*)::text from products where organization_id='"+organization+"'" )).isEqualTo("2");
                assertThat(value(connection,"select default_vat_rate::text from products where code='BEFORE'")).isEqualTo("100.00");
                current.validate();assertThat(current.migrate().migrationsExecuted).isZero();
                assertThat(value(connection,"select default_vat_rate::text from products where code='BEFORE'")).isEqualTo("100.00");
            }
        }
    }
    private static void execute(Connection connection,String sql,Object... parameters) throws SQLException {
        try(var statement=connection.prepareStatement(sql)){for(int i=0;i<parameters.length;i++)statement.setObject(i+1,parameters[i]);statement.executeUpdate();}
    }
    private static String value(Connection connection,String sql) throws SQLException {
        try(var statement=connection.createStatement();var result=statement.executeQuery(sql)){assertThat(result.next()).isTrue();return result.getString(1);}
    }
}
