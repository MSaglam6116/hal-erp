package com.halerp.backend.releasereadiness;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.PostgreSQLContainer;
import java.net.URI;
import java.sql.*;
import java.util.UUID;
import static org.assertj.core.api.Assertions.*;

/** Every datasource is derived only from this newly owned disposable container. */
class InvoiceV61MigrationPostgresTests {
    @Test void freshV1ToV61AndRepeatValidation() throws Exception {
        try(var db=database()) {
            db.start();owned(db);var flyway=flyway(db,null);assertThat(flyway.migrate().migrationsExecuted).isEqualTo(61);
            flyway.validate();assertThat(flyway.migrate().migrationsExecuted).isZero();
            try(var c=connection(db)) {
                assertThat(value(c,"select count(*)::text from information_schema.columns where table_name='einvoice_submissions' and column_name in ('preview_intent','issued_preview','preview_version') and is_nullable='YES'")).isEqualTo("3");
                assertThat(value(c,"select count(*)::text from pg_trigger where tgname='trg_einvoice_preview_history' and not tgisinternal")).isEqualTo("1");
            }
        }
    }
    @Test void populatedV60UpgradePreservesLegacyAcceptedInvoiceAndProductWithoutInventingVat() throws Exception {
        try(var db=database()) {
            db.start();owned(db);flyway(db,"60").migrate();
            UUID org=UUID.randomUUID(),account=UUID.randomUUID(),submission=UUID.randomUUID(),product=UUID.randomUUID();
            try(var c=connection(db)) {
                execute(c,"insert into organizations(id,name,code,active,created_at,updated_at) values(?,'Synthetic V61',?,true,now(),now())",org,"IA61-"+org);
                execute(c,"insert into products(id,organization_id,code,name,default_unit,active,created_at,updated_at,search_text,default_vat_rate) values(?,?,'LEGACY','Synthetic','KG',true,now(),now(),'SYNTHETIC',1.00)",product,org);
                execute(c,"insert into einvoice_accounts(id,organization_id,label,environment_profile,sender_vkn,sender_alias,enabled,credential_ciphertext,credential_nonce,credential_format_version,credential_key_version,credential_version,credentials_updated_at,created_at,updated_at) values(?,?,'Synthetic legacy','DEMO','1111111111','urn:mail:synthetic',true,decode(repeat('00',17),'hex'),decode(repeat('00',12),'hex'),1,1,1,now(),now(),now())",account,org);
                execute(c,"insert into einvoice_submissions(id,organization_id,account_id,document_type,invoice_number,invoice_uuid,receiver_vkn,status,attempt_count,sent_at,created_at,updated_at) values(?,?,?,'EARSIV','EAR2026000000001',?,'2222222222','SUCCESS',1,now(),now(),now())",submission,org,account,UUID.randomUUID().toString());
                String fingerprint=value(c,"select md5(concat_ws('|',invoice_number,invoice_uuid,status,attempt_count,sent_at)) from einvoice_submissions");
                var latest=flyway(db,null);assertThat(latest.migrate().migrationsExecuted).isEqualTo(1);
                latest.validate();assertThat(latest.info().current().getVersion().getVersion()).isEqualTo("61");
                assertThat(value(c,"select md5(concat_ws('|',invoice_number,invoice_uuid,status,attempt_count,sent_at)) from einvoice_submissions")).isEqualTo(fingerprint);
                assertThat(value(c,"select count(*)::text from einvoice_submissions where issued_preview is null and preview_intent is null and preview_version is null and status='SUCCESS'")).isEqualTo("1");
                assertThat(value(c,"select default_vat_rate::text from products where code='LEGACY'")).isEqualTo("1.00");
                assertThatThrownBy(()->execute(c,"update einvoice_submissions set issued_preview='{}'::jsonb where id=?",submission)).isInstanceOf(SQLException.class);
                assertThatThrownBy(()->execute(c,"update einvoice_submissions set preview_version=1 where id=?",submission)).isInstanceOf(SQLException.class);
                assertThatThrownBy(()->execute(c,"update einvoice_submissions set preview_intent='[]'::jsonb where id=?",submission)).isInstanceOf(SQLException.class);
                assertThat(value(c,"select count(*)::text from einvoice_submissions where issued_preview is null and preview_intent is null")).isEqualTo("1");
                assertThat(latest.migrate().migrationsExecuted).isZero();
            }
        }
    }
    private static PostgreSQLContainer<?> database(){return new PostgreSQLContainer<>("postgres:17-alpine").withDatabaseName("ia61_"+UUID.randomUUID().toString().replace("-","")).withReuse(false);}
    private static void owned(PostgreSQLContainer<?> db){var uri=URI.create(db.getJdbcUrl().substring(5));assertThat(db.isRunning()).isTrue();assertThat(uri.getHost()).isEqualTo(db.getHost());assertThat(uri.getPort()).isEqualTo(db.getMappedPort(5432));assertThat(uri.getPath()).isEqualTo("/"+db.getDatabaseName());}
    private static Flyway flyway(PostgreSQLContainer<?> db,String target){var config=Flyway.configure().dataSource(db.getJdbcUrl(),db.getUsername(),db.getPassword()).locations("classpath:db/migration").cleanDisabled(true).validateOnMigrate(true);if(target!=null)config.target(target);return config.load();}
    private static Connection connection(PostgreSQLContainer<?> db)throws SQLException{return DriverManager.getConnection(db.getJdbcUrl(),db.getUsername(),db.getPassword());}
    private static void execute(Connection c,String sql,Object...args)throws SQLException{try(var s=c.prepareStatement(sql)){for(int i=0;i<args.length;i++)s.setObject(i+1,args[i]);s.executeUpdate();}}
    private static String value(Connection c,String sql)throws SQLException{try(var s=c.createStatement();var r=s.executeQuery(sql)){assertThat(r.next()).isTrue();return r.getString(1);}}
}
