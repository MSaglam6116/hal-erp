package com.halerp.backend.businessnumber;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import javax.sql.DataSource;
import java.sql.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.IntStream;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BusinessNumberPostgresTests {
    @Autowired DataSource dataSource;
    private Schema runtime;

    @BeforeAll void prepare() throws Exception { runtime = new Schema("31"); }
    @AfterAll void cleanup() throws Exception {
        if (runtime != null) runtime.close();
        try (Connection c=dataSource.getConnection()) {
            assertThat(scalar(c,"select count(*)::text from information_schema.schemata where schema_name like 'numbering_test_%'"))
                    .as("no disposable numbering schemas remain").isEqualTo("0");
        }
    }

    @Test void allTypesStartAtOneAndAllocateSequentiallyWithIndependentOrganizationScope() throws Exception {
        Fixture a = fixture(runtime), b = fixture(runtime);
        Map<String,String> prefixes = Map.of("SALE","STS","GOODS_RECEIPT","MKB","LOT","LOT",
                "CUSTOMER","MUS","PRODUCER","URE","CUSTOMER_COLLECTION","THS","PRODUCER_PAYMENT","ODM",
                "STOCK_ADJUSTMENT","SDZ","STOCK_TRANSFER","STR","TREASURY_TRANSFER","KTR");
        for (var entry : prefixes.entrySet()) {
            // fixture() already inserts one customer through the automatic trigger.
            int first = entry.getKey().equals("CUSTOMER") ? 2 : 1;
            assertThat(allocate(runtime,a.org,entry.getKey())).isEqualTo(entry.getValue()+"-"+String.format(Locale.ROOT,"%06d",first));
            assertThat(allocate(runtime,a.org,entry.getKey())).endsWith(String.format(Locale.ROOT,"%06d",first+1));
            assertThat(allocate(runtime,b.org,entry.getKey())).endsWith(String.format(Locale.ROOT,"%06d",first));
        }
    }

    @Test void hundredConcurrentCommittedSalesAcrossTwoBranchesHaveUniqueOrganizationWideReferences() throws Exception {
        Fixture f = fixture(runtime);
        int threads = 4, each = 25;
        CyclicBarrier start = new CyclicBarrier(threads);
        Set<String> assigned = ConcurrentHashMap.newKeySet();
        try (ExecutorService workers = Executors.newFixedThreadPool(threads)) {
            List<Future<?>> tasks = new ArrayList<>();
            for (int worker = 0; worker < threads; worker++) {
                final int index = worker;
                tasks.add(workers.submit(() -> {
                    start.await(20, TimeUnit.SECONDS);
                    for (int i = 0; i < each; i++) {
                        String value = sale(runtime, f, index % 2 == 0 ? f.branch : f.otherBranch, null).number;
                        assertThat(assigned.add(value)).as("concurrent reference must be unique").isTrue();
                    }
                    return null;
                }));
            }
            for (Future<?> task : tasks) task.get(90, TimeUnit.SECONDS);
        }
        assertThat(assigned).containsExactlyInAnyOrderElementsOf(IntStream.rangeClosed(1,100)
                .mapToObj(i -> String.format(Locale.ROOT,"STS-%06d",i)).toList());
        try (Connection c = runtime.connection()) {
            assertThat(scalar(c,"select count(distinct sale_number)::text from sales where organization_id=?",f.org)).isEqualTo("100");
        }
    }

    @Test void paddingIsMinimumWidthAndCounterIsNotResetByCancellationOrPhysicalRemoval() throws Exception {
        Fixture f = fixture(runtime);
        Document first = sale(runtime,f,f.branch,null);
        assertThat(first.number).isEqualTo("STS-000001");
        try (Connection c = runtime.connection()) {
            execute(c,"update sales set status='CANCELLED' where id=?",first.id);
            c.commit();
        }
        assertThat(sale(runtime,f,f.otherBranch,null).number).isEqualTo("STS-000002");
        // Test-only direct removal in a disposable schema: even this cannot reset the persistent counter.
        try (Connection c = runtime.connection()) { execute(c,"delete from sales where id=?",first.id); c.commit(); }
        assertThat(sale(runtime,f,f.branch,null).number).isEqualTo("STS-000003");
        try (Connection c = runtime.connection()) {
            execute(c,"update business_number_sequences set current_value=999999 where organization_id=? and number_type='SALE'",f.org);c.commit();
        }
        assertThat(sale(runtime,f,f.branch,null).number).isEqualTo("STS-1000000");
    }

    @Test void immutableReferenceAndTenantAndMonotonicCounterAreProtectedInDatabase() throws Exception {
        Fixture f = fixture(runtime), other = fixture(runtime);
        Document first = sale(runtime,f,f.branch,null);
        sqlFailure(runtime,"update sales set sale_number='STS-999999' where id=?",first.id,"23514");
        sqlFailure(runtime,"update sales set organization_id=? where id='"+first.id+"'",other.org,"23514");
        sqlFailure(runtime,"update business_number_sequences set current_value=0 where organization_id=? and number_type='SALE'",f.org,"23514");
        sqlFailure(runtime,"delete from business_number_sequences where organization_id=? and number_type='SALE'",f.org,"23514");
        assertThatThrownBy(() -> sale(runtime,f,f.otherBranch,first.number)).isInstanceOf(SQLException.class)
                .satisfies(e -> assertThat(((SQLException)e).getSQLState()).isEqualTo("23505"));
        assertThat(sale(runtime,other,other.branch,null).number).isEqualTo(first.number);
    }

    @Test void controlledLegacyInsertAdvancesCounterWithoutChangingItsLabel() throws Exception {
        Fixture f = fixture(runtime);
        assertThat(sale(runtime,f,f.branch,"STS-104").number).isEqualTo("STS-104");
        assertThat(sale(runtime,f,f.branch,null).number).isEqualTo("STS-000105");
        assertThat(sale(runtime,f,f.branch,"legacy-document-A").number).isEqualTo("legacy-document-A");
        assertThat(sale(runtime,f,f.branch,null).number).isEqualTo("STS-000106");
    }

    @Test void failedCreationRollsBackAllocationWithDocumentAndDoesNotConsumeACommittedIdentifier() throws Exception {
        Fixture f = fixture(runtime);
        try (Connection c = runtime.connection()) {
            assertThat(scalar(c,"select next_business_number(?, 'SALE')",f.org)).isEqualTo("STS-000001");
            c.rollback();
        }
        assertThat(sale(runtime,f,f.branch,null).number).isEqualTo("STS-000001");
    }

    @Test void migrationPreservesHistoricalLabelsAndBackfillsOnlyMissingReferencesAboveHistoricalMaximum() throws Exception {
        try (Schema legacy = new Schema("29")) {
            Fixture f = fixture(legacy);
            sale(legacy,f,f.branch,"STS-1"); sale(legacy,f,f.branch,"STS-104");
            sale(legacy,f,f.branch,"SALE-200"); sale(legacy,f,f.branch,"unparseable-source");
            Document missing = sale(legacy,f,f.branch," ");
            Document historicalLot = receivingLot(legacy,f,"2026-MAIN-000104");
            legacy.migrate("30");
            try (Connection c = legacy.connection()) {
                assertThat(scalar(c,"select sale_number from sales where id=?",missing.id)).isEqualTo("STS-000201");
                assertThat(scalar(c,"select count(*)::text from sales where organization_id=? and sale_number in ('STS-1','STS-104','SALE-200','unparseable-source')",f.org)).isEqualTo("4");
                assertThat(scalar(c,"select business_number from customers where id=?",f.customer)).isEqualTo("MUS-000001");
            }
            assertThat(sale(legacy,f,f.otherBranch,null).number).isEqualTo("STS-000202");
            legacy.migrate("31");
            try (Connection c = legacy.connection()) {
                assertThat(scalar(c,"select lot_number from lots where id=?",historicalLot.id)).isEqualTo("2026-MAIN-000104");
            }
            assertThat(receivingLot(legacy,f,null).number).isEqualTo("LOT-000105");
            assertThat(receivingLot(legacy,f,"2026-MAIN-000200").number).isEqualTo("2026-MAIN-000200");
            assertThat(receivingLot(legacy,f,null).number).isEqualTo("LOT-000201");
        }
    }

    @Test void migrationDetectsLegacyCrossBranchDuplicatesAndRollsBackInsteadOfRenumbering() throws Exception {
        try (Schema legacy = new Schema("29")) {
            Fixture f = fixture(legacy);
            sale(legacy,f,f.branch,"STS-1"); sale(legacy,f,f.otherBranch,"STS-1");
            assertThatThrownBy(() -> legacy.migrate("30")).hasStackTraceContaining("duplicate organization-scoped reference groups");
            try (Connection c = legacy.connection()) {
                assertThat(scalar(c,"select count(*)::text from sales where organization_id=? and sale_number='STS-1'",f.org)).isEqualTo("2");
                assertThat(scalar(c,"select count(*)::text from information_schema.tables where table_schema=? and table_name='business_number_sequences'",legacy.name)).isEqualTo("0");
            }
        }
    }

    private String allocate(Schema schema, UUID org, String type) throws Exception {
        try(Connection c=schema.connection()) {String n=scalar(c,"select next_business_number(?,?)",org,type);c.commit();return n;}
    }
    private static Fixture fixture(Schema schema) throws Exception {
        UUID org=UUID.randomUUID(), company=UUID.randomUUID(), branch=UUID.randomUUID(), other=UUID.randomUUID(),customer=UUID.randomUUID();
        try(Connection c=schema.connection()) {
            execute(c,"insert into organizations(id,name,code,active,created_at,updated_at) values(?,'Numbering fixture',?,true,now(),now())",org,"NUM-"+org);
            execute(c,"insert into companies(id,organization_id,name,active,created_at,updated_at) values(?,?,'Fixture company',true,now(),now())",company,org);
            for(UUID b:List.of(branch,other))execute(c,"insert into branches(id,company_id,name,code,city,active,created_at,updated_at) values(?,?,'Fixture branch',?,'Test city',true,now(),now())",b,company,b.toString());
            execute(c,"insert into customers(id,organization_id,customer_type,name,active,created_at,updated_at) values(?,?,'COMPANY','Fixture customer',true,now(),now())",customer,org);
            c.commit();
        }
        return new Fixture(org,company,branch,other,customer);
    }
    private static Document sale(Schema schema,Fixture f,UUID branch,String number) throws Exception {
        UUID id=UUID.randomUUID();
        try(Connection c=schema.connection()) {
            String assigned=scalar(c,"insert into sales(id,organization_id,company_id,branch_id,customer_id,sale_number,sale_date,status,subtotal,charge_total,total_amount,created_at,updated_at) values(?,?,?,?,?,?,current_date,'DRAFT',0,0,0,now(),now()) returning sale_number",id,f.org,f.company,branch,f.customer,number);
            c.commit();return new Document(id,assigned);
        }
    }
    private static void sqlFailure(Schema schema,String sql,Object value,String state) throws Exception {
        try(Connection c=schema.connection()){assertThatThrownBy(()->execute(c,sql,value)).isInstanceOf(SQLException.class)
                .satisfies(e->assertThat(((SQLException)e).getSQLState()).isEqualTo(state));c.rollback();}
    }
    private static Document receivingLot(Schema schema,Fixture f,String number) throws Exception {
        UUID producer=UUID.randomUUID(), product=UUID.randomUUID(), receipt=UUID.randomUUID(), item=UUID.randomUUID(), lot=UUID.randomUUID();
        try(Connection c=schema.connection()) {
            execute(c,"insert into producers(id,organization_id,producer_type,name,active,created_at,updated_at) values(?,?,'COMPANY','Legacy producer',true,now(),now())",producer,f.org);
            execute(c,"insert into products(id,organization_id,code,name,search_text,default_unit,active,created_at,updated_at) values(?,?,?,'Legacy product','legacy product','KG',true,now(),now())",product,f.org,"SKU-"+product);
            execute(c,"insert into goods_receipts(id,organization_id,company_id,branch_id,producer_id,receipt_number,receipt_date,status,created_at,updated_at) values(?,?,?,?,?,?,current_date,'COMPLETED',now(),now())",receipt,f.org,f.company,f.branch,producer,"legacy-"+receipt);
            execute(c,"insert into goods_receipt_items(id,goods_receipt_id,product_id,quantity,unit) values(?,?,?,1,'KG')",item,receipt,product);
            String assigned=scalar(c,"insert into lots(id,organization_id,company_id,branch_id,producer_id,product_id,goods_receipt_id,goods_receipt_item_id,lot_number,received_quantity,unit,received_at,active,origin_type) values(?,?,?,?,?,?,?,?,?,1,'KG',now(),true,'GOODS_RECEIPT') returning lot_number",lot,f.org,f.company,f.branch,producer,product,receipt,item,number);
            c.commit();return new Document(lot,assigned);
        }
    }
    private static void execute(Connection c,String sql,Object... args) throws SQLException {
        try(PreparedStatement q=c.prepareStatement(sql)){for(int i=0;i<args.length;i++)q.setObject(i+1,args[i]);q.executeUpdate();}
    }
    private static String scalar(Connection c,String sql,Object... args) throws SQLException {
        try(PreparedStatement q=c.prepareStatement(sql)){for(int i=0;i<args.length;i++)q.setObject(i+1,args[i]);try(ResultSet r=q.executeQuery()){assertThat(r.next()).isTrue();return r.getString(1);}}
    }
    private record Fixture(UUID org,UUID company,UUID branch,UUID otherBranch,UUID customer){}
    private record Document(UUID id,String number){}

    private class Schema implements AutoCloseable {
        final String name="numbering_test_"+UUID.randomUUID().toString().replace("-","");
        Schema(String target) throws Exception {try{migrate(target);}catch(Exception e){close();throw e;}}
        void migrate(String target){Flyway.configure().dataSource(dataSource).schemas(name).defaultSchema(name).target(target).load().migrate();}
        Connection connection() throws SQLException {
            Connection c=dataSource.getConnection();c.setAutoCommit(false);
            // Neon transaction pooling: schema must be set in every transaction, not only on the session.
            try(Statement s=c.createStatement()){s.execute("SET LOCAL search_path TO "+name);}return c;
        }
        public void close() throws Exception {
            if(!name.matches("numbering_test_[a-f0-9]{32}"))throw new IllegalStateException("Unsafe disposable schema");
            try(Connection c=dataSource.getConnection();Statement s=c.createStatement()){s.execute("DROP SCHEMA IF EXISTS "+name+" CASCADE");}
        }
    }
}
