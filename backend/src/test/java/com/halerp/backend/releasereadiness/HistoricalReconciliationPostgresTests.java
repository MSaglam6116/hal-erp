package com.halerp.backend.releasereadiness;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.*;
import org.testcontainers.containers.PostgreSQLContainer;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;
import java.util.*;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.*;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class HistoricalReconciliationPostgresTests {
    private final PostgreSQLContainer<?> clean = container("clean");
    private final PostgreSQLContainer<?> historical = container("historical");
    private final Map<String, String> sections = new LinkedHashMap<>();
    private final Map<String, UUID> lots = new HashMap<>();
    private UUID producer, otherProducer, receipt, intermediateSame, intermediateConflict;
    private Scope scope, otherScope;
    private UUID purchaseDraft, consignmentDraft, unconvertedDraft, foreignDraft, goodsReceipt;

    @BeforeAll void prepareDisposableDatabases() throws Exception {
        // Split at the pack's explicit section markers, not SQL grammar/semicolons.
        String source = Files.readString(Path.of("../scripts/reconciliation/HistoricalReconciliationDetection.sql"));
        for (String section : source.split("(?m)^-- Finding: ")) {
            if (section.startsWith("-- READ-ONLY")) continue;
            int end = section.indexOf('\n');
            String key = section.substring(0, end).trim();
            assertThat(sections.put(key, "-- Finding: " + section)).isNull();
        }
        assertThat(sections).hasSize(28);
        clean.start(); migrate(clean, null); readerRole(clean);
        historical.start(); migrate(historical, "56");
        try (Connection c = owner(historical)) {
            c.setAutoCommit(false);
            scope = scope(c); otherScope = scope(c);
            producer = scope.producer; otherProducer = UUID.randomUUID();
            execute(c, "insert into producers(id,organization_id,producer_type,name,created_at,updated_at) values (?,?,'INDIVIDUAL','Synthetic other',now(),now())", otherProducer, scope.organization);
            receipt = UUID.randomUUID(); UUID item = UUID.randomUUID();
            execute(c, """
                insert into consignment_receipts(id,organization_id,company_id,branch_id,producer_id,receipt_number,receipt_date,status,created_by_user_id,created_at,updated_at)
                values (?,?,?,?,?,'',current_date,'DRAFT',?,now(),now())
                """, receipt, scope.organization, scope.company, scope.branch, producer, scope.user);
            execute(c, "insert into consignment_receipt_items(id,consignment_receipt_id,product_id,quantity,unit) values (?,?,?,10,'KG')", item, receipt, scope.product);
            UUID terminal = terminal(c, scope, receipt, item);
            lots.put("valid", transfer(c, scope, terminal));
            intermediateSame = transfer(c, scope, terminal);
            lots.put("same", transfer(c, scope, intermediateSame));
            intermediateConflict = transfer(c, scope, terminal);
            lots.put("conflict", transfer(c, scope, intermediateConflict));
            lots.put("tenant", transfer(c, otherScope, terminal));
            UUID otherProduct = UUID.randomUUID();
            execute(c, "insert into products(id,organization_id,code,name,search_text,default_unit,created_at,updated_at) values (?,?,'OTHER','Synthetic','synthetic','KG',now(),now())", otherProduct, scope.organization);
            Scope differentProduct = new Scope(scope.organization, scope.company, scope.branch, scope.destination, scope.user, scope.producer, otherProduct, scope.account);
            lots.put("product", transfer(c, differentProduct, terminal));
            seedDrafts(c);
            c.commit();
        }
        migrate(historical, null);
        try (Connection c = owner(historical)) {
            // A later writer can populate ownership on an intermediate historical lot.
            // V57's check is enforced normally; no constraints/triggers are disabled.
            execute(c, "update lots set producer_id=? where id=?", producer, intermediateSame);
            execute(c, "update lots set producer_id=? where id=?", otherProducer, intermediateConflict);
        }
        readerRole(historical);
    }

    @AfterAll void cleanup() { historical.stop(); clean.stop(); }

    @TestFactory Stream<DynamicTest> all28SectionsExecuteOnFreshV61WithSelectOnlyRole() {
        return sections.entrySet().stream().map(section -> DynamicTest.dynamicTest(section.getKey(), () -> {
            try (Connection c = reader(clean)) {
                assertThat(rows(c, section.getValue())).isNotNull();
                c.rollback();
            }
        }));
    }

    @Test void fullSeededPackDoesNotChangeAnyTableSequenceOrSchemaObject() throws Exception {
        Map<String,String> before = snapshot(historical);
        try (Connection c = reader(historical)) {
            assertThat(single(c, "select current_user")).isEqualTo("halerp_reconciliation_reader");
            assertThat(single(c, "show transaction_read_only")).isEqualTo("on");
            for (var section : sections.entrySet()) rows(c, section.getValue());
            c.commit();
        }
        assertThat(snapshot(historical)).isEqualTo(before);
    }

    @Test void roleCannotWriteOrCreateEvenOutsideReadOnlyTransaction() throws Exception {
        try (Connection c = owner(clean)) {
            execute(c, "set role halerp_reconciliation_reader");
            // Prove no business-table DML privilege without attempting any DML.
            assertThat(rows(c, """
                select c.relname from pg_class c join pg_namespace n on n.oid=c.relnamespace
                where n.nspname='public' and c.relkind in ('r','p')
                  and has_table_privilege(current_user,c.oid,'INSERT,UPDATE,DELETE,TRUNCATE')
                """)).isEmpty();
            assertThatThrownBy(() -> execute(c, "create table public.forbidden_reconciliation_probe(id integer)"))
                    .isInstanceOfSatisfying(SQLException.class, e -> assertThat(e.getSQLState()).isEqualTo("42501"));
            assertThatThrownBy(() -> execute(c, "create temporary table forbidden_reconciliation_probe(id integer)"))
                    .isInstanceOfSatisfying(SQLException.class, e -> assertThat(e.getSQLState()).isEqualTo("42501"));
        }
    }

    @Test void bothCorrectedSectionsHaveNoCandidatesInEmptySchema() throws Exception {
        try (Connection c = reader(clean)) {
            assertThat(rows(c, sections.get("Stage4:S4-C1"))).isEmpty();
            assertThat(rows(c, sections.get("Stage8:S8-C6"))).isEmpty();
            c.rollback();
        }
    }

    @Test void f07OneProvenAncestryReportsProducerAndReceipt() throws Exception {
        Map<String,Object> row = lot("valid");
        assertThat(row.get("evidence_status")).isEqualTo("SAFE_PROVEN");
        assertThat(row.get("producer_identity_count")).isEqualTo(1L);
        assertThat(row.get("proven_producer_id")).isEqualTo(producer);
        assertThat(row.get("terminal_receipt_id")).isEqualTo(receipt);
        assertThat(row.get("automatic_repair")).isEqualTo("PROPOSE_ONLY_AFTER_OPERATOR_APPROVAL");
    }

    @Test void f07RepeatedSameProducerIsStillOneIdentity() throws Exception {
        Map<String,Object> row = lot("same");
        assertThat(row.get("evidence_status")).isEqualTo("SAFE_PROVEN");
        assertThat(row.get("producer_identity_count")).isEqualTo(1L);
        assertThat(row.get("traversed_depth")).isEqualTo(2);
        assertThat(row.get("proven_producer_id")).isEqualTo(producer);
    }

    @Test void f07ConflictingProducersRemainAmbiguousWithoutChosenProducer() throws Exception {
        Map<String,Object> row = lot("conflict");
        assertThat(row.get("evidence_status")).isEqualTo("AMBIGUOUS");
        assertThat(row.get("producer_identity_count")).isEqualTo(2L);
        assertThat(row.get("proven_producer_id")).isNull();
        assertThat(row.get("automatic_repair")).isEqualTo("NO");
    }

    @Test void f07CrossTenantAndProductLineagesAreNeverSafe() throws Exception {
        assertThat(lot("tenant")).containsEntry("evidence_status", "AMBIGUOUS").containsEntry("organization_mismatch", true);
        assertThat(lot("product")).containsEntry("evidence_status", "AMBIGUOUS").containsEntry("product_mismatch", true);
    }

    @Test void f11PurchaseAndConsignmentRelationsAreReturnedAsIntentUnknownNotCorruption() throws Exception {
        Map<UUID,Map<String,Object>> rows = drafts();
        assertThat(rows.get(purchaseDraft)).containsEntry("converted_goods_receipt_id", goodsReceipt)
                .containsEntry("converted_consignment_receipt_id", null)
                .containsEntry("evidence_status", "UNKNOWN_OPERATOR_INTENT").containsEntry("recommended_bucket", "AMBIGUOUS");
        assertThat(rows.get(consignmentDraft)).containsEntry("converted_consignment_receipt_id", receipt)
                .containsEntry("converted_goods_receipt_id", null).containsEntry("recommended_bucket", "AMBIGUOUS");
    }

    @Test void f11MissingConversionAndCrossOrgAuditDoNotFabricateEvidence() throws Exception {
        Map<UUID,Map<String,Object>> rows = drafts();
        assertThat(rows.get(unconvertedDraft)).containsEntry("status", "DRAFT")
                .containsEntry("converted_goods_receipt_id", null).containsEntry("audit_event_count", 1L);
        assertThat(rows.get(purchaseDraft)).containsEntry("audit_event_count", 0L);
        assertThat(rows.get(foreignDraft)).containsEntry("organization_id", otherScope.organization)
                .containsEntry("evidence_status", "UNKNOWN_OPERATOR_INTENT");
        // A missing conversion relation in CONVERTED state is not a valid current-schema fixture.
        try (Connection c = owner(historical)) {
            assertThatThrownBy(() -> execute(c, "update inbound_shipment_drafts set converted_goods_receipt_id=null where id=?", purchaseDraft))
                    .isInstanceOfSatisfying(SQLException.class, e -> assertThat(e.getSQLState()).isEqualTo("23514"));
        }
    }

    private Map<String,Object> lot(String name) throws Exception {
        try (Connection c = reader(historical)) {
            return rows(c, sections.get("Stage4:S4-C1")).stream()
                    .filter(row -> lots.get(name).equals(row.get("entity_id"))).findFirst().orElseThrow();
        }
    }
    private Map<UUID,Map<String,Object>> drafts() throws Exception {
        Map<UUID,Map<String,Object>> result = new HashMap<>();
        try (Connection c = reader(historical)) {
            for (var row : rows(c, sections.get("Stage8:S8-C6"))) result.put((UUID)row.get("entity_id"), row);
        }
        return result;
    }
    private void seedDrafts(Connection c) throws Exception {
        goodsReceipt = UUID.randomUUID();
        execute(c, "insert into goods_receipts(id,organization_id,company_id,branch_id,producer_id,receipt_number,receipt_date,status,created_at,updated_at) values (?,?,?,?,?,'',current_date,'DRAFT',now(),now())", goodsReceipt, scope.organization, scope.company, scope.branch, producer);
        purchaseDraft = draft(c, scope, "PURCHASE", goodsReceipt);
        consignmentDraft = draft(c, scope, "CONSIGNMENT", receipt);
        unconvertedDraft = draft(c, scope, null, null);
        foreignDraft = draft(c, otherScope, null, null);
        execute(c, """
            insert into audit_events(id,organization_id,actor_user_id,entity_type,entity_id,action,occurred_at,metadata_json)
            values (?,?,?,'HKS_INBOUND_SHIPMENT',?,'CREATE',now(),'{}'::jsonb)
            """, UUID.randomUUID(), scope.organization, scope.user, unconvertedDraft);
        execute(c, """
            insert into audit_events(id,organization_id,actor_user_id,entity_type,entity_id,action,occurred_at,metadata_json)
            values (?,?,?,'HKS_INBOUND_SHIPMENT',?,'CREATE',now(),'{}'::jsonb)
            """, UUID.randomUUID(), otherScope.organization, otherScope.user, purchaseDraft);
    }
    private UUID draft(Connection c, Scope s, String type, UUID converted) throws Exception {
        UUID id = UUID.randomUUID();
        execute(c, """
            insert into inbound_shipment_drafts(id,organization_id,account_id,branch_id,producer_id,status,grouping_key,party_resolution_status,workplace_resolution_status,created_by_user_id,created_at,updated_at,converted_receipt_type,converted_goods_receipt_id,converted_consignment_receipt_id,converted_at,converted_by_user_id)
            values (?,?,?,?,?,?,?,'MATCHED','MATCHED',?,now(),now(),?,?,?,case when ?::text is null then null else now() end,?)
            """, id,s.organization,s.account,s.branch,s.producer,type==null?"DRAFT":"CONVERTED",id.toString(),s.user,type,
                "PURCHASE".equals(type)?converted:null,"CONSIGNMENT".equals(type)?converted:null,type,type==null?null:s.user);
        return id;
    }
    private static Scope scope(Connection c) throws Exception {
        Scope s = new Scope(UUID.randomUUID(),UUID.randomUUID(),UUID.randomUUID(),UUID.randomUUID(),UUID.randomUUID(),UUID.randomUUID(),UUID.randomUUID(),UUID.randomUUID());
        execute(c,"insert into organizations(id,name,code,created_at,updated_at) values (?,'Synthetic',?,now(),now())",s.organization,s.organization.toString());
        execute(c,"insert into companies(id,organization_id,name,created_at,updated_at) values (?,?,'Synthetic',now(),now())",s.company,s.organization);
        for(UUID branch : List.of(s.branch,s.destination)) execute(c,"insert into branches(id,company_id,name,code,city,created_at,updated_at) values (?,?,'Synthetic',?,'Synthetic',now(),now())",branch,s.company,branch.toString());
        execute(c,"insert into app_users(id,organization_id,username,password_hash,first_name,last_name,created_at,updated_at) values (?,?,?,'synthetic-noncredential','Synthetic','Fixture',now(),now())",s.user,s.organization,s.user.toString());
        execute(c,"insert into producers(id,organization_id,producer_type,name,created_at,updated_at) values (?,?,'INDIVIDUAL','Synthetic',now(),now())",s.producer,s.organization);
        execute(c,"insert into products(id,organization_id,code,name,search_text,default_unit,created_at,updated_at) values (?,?,'SYNTHETIC','Synthetic','synthetic','KG',now(),now())",s.product,s.organization);
        execute(c,"""
            insert into hks_accounts(id,organization_id,label,credential_ciphertext,credential_nonce,credential_format_version,credential_key_version,credentials_updated_at,created_at,updated_at)
            values (?,?,'Synthetic disabled',decode(repeat('00',17),'hex'),decode(repeat('00',12),'hex'),1,1,now(),now(),now())
            """,s.account,s.organization);
        return s;
    }
    private static UUID terminal(Connection c, Scope s, UUID receipt, UUID item) throws Exception {
        UUID id=UUID.randomUUID();
        execute(c,"""
            insert into lots(id,organization_id,company_id,branch_id,product_id,producer_id,consignment_receipt_id,consignment_receipt_item_id,lot_number,received_quantity,unit,received_at,origin_type,acquisition_type)
            values (?,?,?,?,?,?,?,?,?,10,'KG',now(),'CONSIGNMENT_RECEIPT','CONSIGNMENT')
            """,id,s.organization,s.company,s.branch,s.product,s.producer,receipt,item,"SYN-"+id);
        return id;
    }
    private static UUID transfer(Connection c, Scope s, UUID source) throws Exception {
        UUID transfer=UUID.randomUUID(),id=UUID.randomUUID();
        execute(c,"""
            insert into stock_transfers(id,organization_id,source_branch_id,destination_branch_id,transfer_number,transfer_date,status,created_by_user_id,created_at,updated_at)
            values (?,?,?,?,'',current_date,'DRAFT',?,now(),now())
            """,transfer,s.organization,s.branch,s.destination,s.user);
        execute(c,"""
            insert into lots(id,organization_id,company_id,branch_id,product_id,stock_transfer_id,source_lot_id,lot_number,received_quantity,unit,received_at,origin_type,acquisition_type)
            values (?,?,?,?,?,?,?, ?,10,'KG',now(),'STOCK_TRANSFER','CONSIGNMENT')
            """,id,s.organization,s.company,s.destination,s.product,transfer,source,"SYN-"+id);
        return id;
    }
    private record Scope(UUID organization,UUID company,UUID branch,UUID destination,UUID user,UUID producer,UUID product,UUID account) {}
    private static PostgreSQLContainer<?> container(String suffix) {
        return new PostgreSQLContainer<>("postgres:17-alpine").withDatabaseName("halerp_reconciliation_"+suffix)
                .withUsername("synthetic_owner").withPassword("synthetic_disposable_only");
    }
    private static Connection owner(PostgreSQLContainer<?> db) throws Exception {
        assertThat(db.isRunning()).isTrue();
        URI uri=URI.create(db.getJdbcUrl().substring(5));
        assertThat(uri.getHost()).isEqualTo(db.getHost());
        assertThat(uri.getPort()).isEqualTo(db.getMappedPort(5432));
        assertThat(uri.getPath()).isEqualTo("/"+db.getDatabaseName());
        return DriverManager.getConnection(db.getJdbcUrl(),db.getUsername(),db.getPassword());
    }
    private static Connection reader(PostgreSQLContainer<?> db) throws Exception {
        Connection c=owner(db);
        execute(c,"set role halerp_reconciliation_reader");c.setReadOnly(true);c.setAutoCommit(false);
        return c;
    }
    private static void readerRole(PostgreSQLContainer<?> db) throws Exception {
        try(Connection c=owner(db)) {
            execute(c,"create role halerp_reconciliation_reader nologin nosuperuser nocreatedb nocreaterole noinherit");
            execute(c,"revoke create on schema public from public");
            execute(c,"revoke temporary on database "+db.getDatabaseName()+" from public");
            execute(c,"grant usage on schema public to halerp_reconciliation_reader");
            execute(c,"grant select on all tables in schema public to halerp_reconciliation_reader");
        }
    }
    private static void migrate(PostgreSQLContainer<?> db,String target) {
        var config=Flyway.configure().dataSource(db.getJdbcUrl(),db.getUsername(),db.getPassword())
                .locations("classpath:db/migration").cleanDisabled(true).validateOnMigrate(true);
        Flyway flyway=(target==null?config:config.target(target)).load();flyway.migrate();flyway.validate();
        assertThat(flyway.info().current().getVersion().getVersion()).isEqualTo(target==null?"61":target);
    }
    private static Map<String,String> snapshot(PostgreSQLContainer<?> db) throws Exception {
        Map<String,String> snapshot=new TreeMap<>();
        try(Connection c=owner(db)) {
            for(var row:rows(c,"select tablename from pg_tables where schemaname='public' order by tablename")) {
                String table=(String)row.get("tablename");
                snapshot.put("table:"+table,single(c,"select md5(coalesce(string_agg(row_to_json(t)::text,'' order by row_to_json(t)::text),'')) from public.\""+table+"\" t"));
            }
            snapshot.put("schema",rows(c,"select table_name,column_name,data_type,is_nullable,column_default from information_schema.columns where table_schema='public' order by table_name,ordinal_position").toString());
            snapshot.put("objects",rows(c,"select c.relname,c.relkind from pg_class c join pg_namespace n on n.oid=c.relnamespace where n.nspname='public' order by c.relname").toString());
            snapshot.put("functions",rows(c,"select p.proname,pg_get_functiondef(p.oid) as definition from pg_proc p join pg_namespace n on n.oid=p.pronamespace where n.nspname='public' order by p.oid").toString());
            snapshot.put("sequences",rows(c,"select * from pg_sequences where schemaname='public' order by sequencename").toString());
        }
        return snapshot;
    }
    private static List<Map<String,Object>> rows(Connection c,String sql) throws Exception {
        try(Statement s=c.createStatement();ResultSet rs=s.executeQuery(sql)) {
            List<Map<String,Object>> result=new ArrayList<>();
            while(rs.next()) {
                Map<String,Object> row=new LinkedHashMap<>();
                for(int i=1;i<=rs.getMetaData().getColumnCount();i++)row.put(rs.getMetaData().getColumnLabel(i),rs.getObject(i));
                result.add(row);
            }
            return result;
        }
    }
    private static String single(Connection c,String sql) throws Exception {return String.valueOf(rows(c,sql).getFirst().values().iterator().next());}
    private static void execute(Connection c,String sql,Object...parameters) throws SQLException {
        try(PreparedStatement s=c.prepareStatement(sql)) {for(int i=0;i<parameters.length;i++)s.setObject(i+1,parameters[i]);s.execute();}
    }
}
