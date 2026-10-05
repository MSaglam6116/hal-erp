package com.halerp.backend.releasereadiness;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestMethodOrder;
import org.testcontainers.containers.PostgreSQLContainer;

import java.net.URI;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Savepoint;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.fail;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class PostgreSQLMigrationRuntimeValidationTests {
    private static final String IMAGE = "postgres:17-alpine";
    private static final String LATEST = "60";

    private PostgreSQLContainer<?> cleanContainer;
    private Flyway cleanFlyway;

    @BeforeAll
    void migrateCleanDisposablePostgres() {
        cleanContainer = newContainer("clean");
        cleanContainer.start();
        assertIsolatedContainer(cleanContainer);
        cleanFlyway = flyway(cleanContainer, null);
        cleanFlyway.migrate();
    }

    @AfterAll
    void stopCleanDisposablePostgres() {
        if (cleanContainer != null) cleanContainer.stop();
    }

    @Test
    @Order(1)
    void cleanInstallAppliesEveryResolvedMigrationThroughV60AndValidates() throws Exception {
        assertMigrationChain(cleanFlyway, cleanContainer, LATEST);
        assertThat(queryString(cleanContainer, "show server_version")).startsWith("17.");
    }

    @Test
    @Order(2)
    void upgradeFromV53AppliesExactlyV54ThroughV60AndPreservesLegacyUnknowns() throws Exception {
        try (PostgreSQLContainer<?> upgrade = newContainer("upgrade")) {
            upgrade.start();
            assertIsolatedContainer(upgrade);

            Flyway through53 = flyway(upgrade, "53");
            through53.migrate();
            assertThat(through53.info().current().getVersion().getVersion()).isEqualTo("53");

            UUID legacyLot = UUID.randomUUID();
            createV53UpgradeFixtures(upgrade, legacyLot);

            Flyway current = flyway(upgrade, null);
            current.migrate();
            assertMigrationChain(current, upgrade, LATEST);
            assertThat(queryStrings(upgrade, """
                    select version from public.flyway_schema_history
                    where success and version::integer between 54 and 60
                    order by installed_rank
                    """)).containsExactly("54", "55", "56", "57", "58", "59", "60");

            assertThat(queryInt(upgrade, "select count(*) from lots where id='" + legacyLot + "' and producer_id is null"))
                    .as("V57 must not fabricate ownership for a historical ambiguous transferred lot")
                    .isEqualTo(1);
            assertThat(queryString(upgrade, "select order_reference from phase1_reference_probe"))
                    .as("V59 must not rewrite a historical order reference")
                    .isEqualTo("HAL-SIP-000041");

            try (Connection connection = connection(upgrade)) {
                connection.setAutoCommit(false);
                execute(connection, "set local session_replication_role = replica");
                expectSqlState(connection, () -> insertTransferredConsignmentLot(connection, UUID.randomUUID()), "23514");
                connection.rollback();
            }
        }
    }

    @Test
    @Order(3)
    void v54EnforcesOneCurrentSubmissionAndTokenOwnedSaleReservation() throws Exception {
        String index = queryString(cleanContainer, """
                select indexdef from pg_indexes
                where schemaname='public' and indexname='uk_einvoice_submissions_sale_current'
                """).toLowerCase(Locale.ROOT);
        assertThat(index).contains("unique index", "on public.einvoice_submissions", "(sale_id)", "status", "failed", "cancelled");
        assertThat(queryInt(cleanContainer, """
                select count(*) from information_schema.columns
                where table_schema='public' and table_name='einvoice_sale_issuance_reservations'
                  and column_name in ('sale_id','organization_id','reservation_token','created_at')
                """)).isEqualTo(4);
        assertThat(queryInt(cleanContainer, """
                select count(*) from pg_constraint
                where conrelid='public.einvoice_sale_issuance_reservations'::regclass
                  and contype in ('p','f','u')
                """)).isEqualTo(4);
        assertThat(queryInt(cleanContainer, """
                select count(*) from pg_trigger
                where tgrelid='public.einvoice_sale_issuance_reservations'::regclass
                  and tgname='trg_einvoice_sale_issuance_reservation_tenant' and not tgisinternal
                """)).isEqualTo(1);

        try (Connection connection = connection(cleanContainer)) {
            connection.setAutoCommit(false);
            execute(connection, "set local session_replication_role = replica");
            UUID organization = UUID.randomUUID();
            UUID account = UUID.randomUUID();
            UUID sale = UUID.randomUUID();
            insertSubmission(connection, organization, account, sale, "PENDING", 1, null, null, null);
            expectSqlState(connection,
                    () -> insertSubmission(connection, organization, account, sale, "PROCESSING", 2, null, null, null),
                    "23505");
            insertSubmission(connection, organization, account, sale, "FAILED", 3, null, null, null);

            UUID token = UUID.randomUUID();
            insertReservation(connection, UUID.randomUUID(), organization, token);
            expectSqlState(connection, () -> insertReservation(connection, UUID.randomUUID(), organization, token), "23505");
            connection.rollback();
        }
    }

    @Test
    @Order(4)
    void v55EnforcesCoherentUniqueCancellationClaims() throws Exception {
        assertThat(queryInt(cleanContainer, """
                select count(*) from information_schema.columns
                where table_schema='public' and table_name='einvoice_submissions'
                  and column_name in ('cancellation_token','cancellation_reason','cancellation_requested_at')
                """)).isEqualTo(3);
        String check = constraintDefinition(cleanContainer, "einvoice_submissions", "ck_einvoice_submissions_cancellation_claim")
                .toLowerCase(Locale.ROOT);
        assertThat(check).contains("cancellation_pending", "cancellation_token is not null",
                "cancellation_reason is not null", "cancellation_requested_at is not null",
                "cancellation_token is null");
        String tokenIndex = queryString(cleanContainer, """
                select indexdef from pg_indexes
                where schemaname='public' and indexname='uk_einvoice_submissions_cancellation_token'
                """).toLowerCase(Locale.ROOT);
        assertThat(tokenIndex).contains("unique index", "cancellation_token", "where", "is not null");

        try (Connection connection = connection(cleanContainer)) {
            connection.setAutoCommit(false);
            execute(connection, "set local session_replication_role = replica");
            UUID organization = UUID.randomUUID();
            UUID account = UUID.randomUUID();
            UUID token = UUID.randomUUID();
            insertSubmission(connection, organization, account, UUID.randomUUID(), "CANCELLATION_PENDING", 10,
                    token, "Synthetic cancellation", Timestamp.from(Instant.now()));
            expectSqlState(connection,
                    () -> insertSubmission(connection, organization, account, UUID.randomUUID(), "CANCELLATION_PENDING", 11,
                            null, "Missing token", Timestamp.from(Instant.now())),
                    "23514");
            expectSqlState(connection,
                    () -> insertSubmission(connection, organization, account, UUID.randomUUID(), "CANCELLATION_PENDING", 12,
                            token, "Duplicate token", Timestamp.from(Instant.now())),
                    "23505");
            connection.rollback();
        }
    }

    @Test
    @Order(5)
    void v56AllowsOnlyCoherentReversedReviewEvidence() throws Exception {
        String check = constraintDefinition(cleanContainer, "producer_consignment_settlements", "ck_pcs_review")
                .toLowerCase(Locale.ROOT);
        assertThat(check).contains("needs_review", "draft", "confirmed", "reversed",
                "review_reason is null", "flagged_for_review_at is null",
                "review_reason is not null", "flagged_for_review_at is not null");

        try (Connection connection = connection(cleanContainer)) {
            connection.setAutoCommit(false);
            execute(connection, "set local session_replication_role = replica");
            insertReversedSettlement(connection, "ICM-RUNTIME-1", null, null);
            insertReversedSettlement(connection, "ICM-RUNTIME-2", "Review evidence", Timestamp.from(Instant.now()));
            expectSqlState(connection,
                    () -> insertReversedSettlement(connection, "ICM-RUNTIME-3", "Half-paired evidence", null),
                    "23514");
            connection.rollback();
        }
    }

    @Test
    @Order(6)
    void v57KeepsLegacyUnknownRowsButEnforcesForwardTransferOwnership() throws Exception {
        String check = constraintDefinition(cleanContainer, "lots", "ck_lots_origin").toLowerCase(Locale.ROOT);
        assertThat(check).contains("origin_type", "stock_transfer", "acquisition_type", "consignment", "producer_id is not null");
        assertThat(queryString(cleanContainer, """
                select convalidated::text from pg_constraint
                where conrelid='public.lots'::regclass and conname='ck_lots_origin'
                """)).isEqualTo("false");
        assertThat(queryInt(cleanContainer, """
                select count(*) from pg_indexes
                where schemaname='public' and tablename='lots'
                  and indexname in ('idx_lots_stock_transfer','idx_lots_source_lot','idx_lots_producer')
                """)).isEqualTo(3);

        try (Connection connection = connection(cleanContainer)) {
            connection.setAutoCommit(false);
            execute(connection, "set local session_replication_role = replica");
            expectSqlState(connection, () -> insertTransferredConsignmentLot(connection, UUID.randomUUID()), "23514");
            connection.rollback();
        }
    }

    @Test
    @Order(7)
    void v58EnforcesPairedOrganizationScopedImmutableAssessmentProvenance() throws Exception {
        assertThat(queryInt(cleanContainer, """
                select count(*) from information_schema.columns
                where table_schema='public' and table_name='hks_rusum_assessments'
                  and column_name in ('input_notification_id','input_evidence_hash')
                """)).isEqualTo(2);
        String foreignKey = constraintDefinition(cleanContainer, "hks_rusum_assessments",
                "fk_hks_rusum_assessment_input_notification").toLowerCase(Locale.ROOT);
        assertThat(foreignKey).contains("foreign key (input_notification_id, organization_id)",
                "references hks_notifications(id, organization_id)");
        String check = constraintDefinition(cleanContainer, "hks_rusum_assessments",
                "ck_hks_rusum_assessment_input_evidence").toLowerCase(Locale.ROOT);
        assertThat(check).contains("input_notification_id is null", "input_evidence_hash is null",
                "input_notification_id is not null", "input_evidence_hash is not null", "length", "64");
        assertThat(queryInt(cleanContainer, """
                select count(*) from pg_indexes
                where schemaname='public' and indexname='idx_hks_rusum_assessment_input_notification'
                """)).isEqualTo(1);
        assertThat(queryInt(cleanContainer, """
                select count(*) from pg_trigger
                where tgrelid='public.hks_rusum_assessments'::regclass
                  and tgname='trg_hks_rusum_assessment_protect_input_evidence' and not tgisinternal
                """)).isEqualTo(1);

        try (Connection connection = connection(cleanContainer)) {
            connection.setAutoCommit(false);
            execute(connection, "set local session_replication_role = replica");
            UUID legacy = insertAssessment(connection, null, null);
            assertThat(legacy).isNotNull();
            expectSqlState(connection, () -> insertAssessment(connection, UUID.randomUUID(), null), "23514");
            UUID bound = insertAssessment(connection, UUID.randomUUID(), "A".repeat(64));
            execute(connection, "set local session_replication_role = origin");
            expectSqlState(connection,
                    () -> execute(connection, "update hks_rusum_assessments set input_evidence_hash=? where id=?",
                            "B".repeat(64), bound),
                    "23514");
            connection.rollback();
        }
    }

    @Test
    @Order(8)
    void v59FormatsMinimumSixDigitsWithoutTruncationThroughProductionFunction() throws Exception {
        String body = queryString(cleanContainer, """
                select pg_get_functiondef('public.assign_and_protect_subscription_order_reference()'::regprocedure)
                """).toLowerCase(Locale.ROOT);
        assertThat(body).contains("nextval('subscription_order_reference_seq'", "greatest(6, length(reference_digits))");
        assertThat(queryString(cleanContainer, """
                select cycle::text from pg_sequences
                where schemaname='public' and sequencename='subscription_order_reference_seq'
                """)).isEqualTo("false");

        try (Connection connection = connection(cleanContainer)) {
            connection.setAutoCommit(false);
            execute(connection, "create temp table phase1_reference_runtime(order_reference varchar(40))");
            execute(connection, """
                    create trigger phase1_reference_runtime_trigger
                    before insert or update on phase1_reference_runtime
                    for each row execute function assign_and_protect_subscription_order_reference()
                    """);
            assertThat(nextReference(connection, 1)).isEqualTo("HAL-SIP-000001");
            assertThat(nextReference(connection, 999_999)).isEqualTo("HAL-SIP-999999");
            assertThat(nextReference(connection, 1_000_000)).isEqualTo("HAL-SIP-1000000");
            connection.rollback();
        }
    }

    private static PostgreSQLContainer<?> newContainer(String label) {
        String database = "halerp_migration_" + label + "_" + UUID.randomUUID().toString().replace("-", "");
        return new PostgreSQLContainer<>(IMAGE)
                .withDatabaseName(database)
                .withUsername("halerp_migration_test")
                .withPassword("halerp_migration_test_only");
    }

    private static void assertIsolatedContainer(PostgreSQLContainer<?> container) {
        assertThat(container.isRunning()).isTrue();
        assertThat(container.getContainerId()).isNotBlank();
        assertThat(container.getDockerImageName()).isEqualTo(IMAGE);
        assertThat(container.getJdbcUrl()).startsWith("jdbc:postgresql://");
        URI databaseUri = URI.create(container.getJdbcUrl().substring("jdbc:".length()));
        assertThat(databaseUri.getScheme()).isEqualTo("postgresql");
        assertThat(databaseUri.getHost()).isEqualTo(container.getHost());
        assertThat(databaseUri.getPort()).isEqualTo(container.getMappedPort(PostgreSQLContainer.POSTGRESQL_PORT));
        assertThat(databaseUri.getPath()).isEqualTo("/" + container.getDatabaseName());
        assertThat(databaseUri.getUserInfo()).isNull();
        assertThat(databaseUri.getFragment()).isNull();
        assertThat(container.getDatabaseName()).startsWith("halerp_migration_");
    }

    private static Flyway flyway(PostgreSQLContainer<?> container, String target) {
        var configuration = Flyway.configure()
                .dataSource(container.getJdbcUrl(), container.getUsername(), container.getPassword())
                .locations("classpath:db/migration")
                .schemas("public")
                .defaultSchema("public")
                .validateOnMigrate(true)
                .cleanDisabled(true);
        return (target == null ? configuration : configuration.target(target)).load();
    }

    private static void assertMigrationChain(Flyway flyway, PostgreSQLContainer<?> container, String expectedLatest)
            throws Exception {
        assertThatCode(flyway::validate).doesNotThrowAnyException();
        assertThat(flyway.info().pending()).isEmpty();
        assertThat(flyway.info().current().getVersion().getVersion()).isEqualTo(expectedLatest);

        List<String> resolved = Arrays.stream(flyway.info().all())
                .map(MigrationInfo::getVersion)
                .filter(version -> version != null)
                .map(version -> version.getVersion())
                .toList();
        assertThat(resolved).isNotEmpty();
        assertThat(resolved.get(resolved.size() - 1)).isEqualTo(expectedLatest);
        assertThat(resolved).doesNotHaveDuplicates();

        List<String> successful = queryStrings(container, """
                select version from public.flyway_schema_history
                where version is not null and success
                order by installed_rank
                """);
        assertThat(successful).containsExactlyElementsOf(resolved);
        assertThat(queryInt(container, "select count(*) from public.flyway_schema_history where not success")).isZero();
        assertThat(queryInt(container, """
                select count(*) from (
                    select version from public.flyway_schema_history
                    where version is not null group by version having count(*) <> 1
                ) duplicates
                """)).isZero();
    }

    private static void createV53UpgradeFixtures(PostgreSQLContainer<?> container, UUID legacyLot) throws Exception {
        try (Connection connection = connection(container)) {
            connection.setAutoCommit(false);
            execute(connection, "set local session_replication_role = replica");
            insertTransferredConsignmentLot(connection, legacyLot);
            // Only the minimal historical lot bypasses FK triggers. The reference probe
            // must execute the real reference trigger installed in the V53 schema.
            execute(connection, "set local session_replication_role = origin");
            execute(connection, "create table phase1_reference_probe(order_reference varchar(40))");
            execute(connection, """
                    create trigger phase1_reference_probe_trigger
                    before insert or update on phase1_reference_probe
                    for each row execute function assign_and_protect_subscription_order_reference()
                    """);
            execute(connection, "select setval('subscription_order_reference_seq', 41, false)");
            assertThat(queryString(connection, "insert into phase1_reference_probe default values returning order_reference"))
                    .isEqualTo("HAL-SIP-000041");
            connection.commit();
        }
    }

    private static void insertTransferredConsignmentLot(Connection connection, UUID id) throws SQLException {
        execute(connection, """
                insert into lots(
                    id,organization_id,company_id,branch_id,product_id,lot_number,received_quantity,
                    unit,received_at,active,origin_type,stock_transfer_id,source_lot_id,acquisition_type
                ) values (?,?,?,?,?,?,1,'KG',now(),true,'STOCK_TRANSFER',?,?, 'CONSIGNMENT')
                """, id, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                "LOT-" + id, UUID.randomUUID(), UUID.randomUUID());
    }

    private static void insertSubmission(Connection connection, UUID organization, UUID account, UUID sale,
                                         String status, int number, UUID cancellationToken,
                                         String cancellationReason, Timestamp cancellationRequestedAt) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                insert into einvoice_submissions(
                    id,organization_id,account_id,invoice_number,invoice_uuid,receiver_vkn,receiver_alias,
                    status,created_at,updated_at,document_type,sale_id,
                    cancellation_token,cancellation_reason,cancellation_requested_at
                ) values (?,?,?,?,?,?,'urn:mail:synthetic',?,now(),now(),'EFATURA',?,?,?,?)
                """)) {
            statement.setObject(1, UUID.randomUUID());
            statement.setObject(2, organization);
            statement.setObject(3, account);
            statement.setString(4, String.format(Locale.ROOT, "ABC2026%09d", number));
            statement.setString(5, UUID.randomUUID().toString());
            statement.setString(6, "1234567890");
            statement.setString(7, status);
            statement.setObject(8, sale);
            statement.setObject(9, cancellationToken);
            statement.setString(10, cancellationReason);
            statement.setTimestamp(11, cancellationRequestedAt);
            statement.executeUpdate();
        }
    }

    private static void insertReservation(Connection connection, UUID sale, UUID organization, UUID token)
            throws SQLException {
        execute(connection, """
                insert into einvoice_sale_issuance_reservations(sale_id,organization_id,reservation_token,created_at)
                values (?,?,?,now())
                """, sale, organization, token);
    }

    private static void insertReversedSettlement(Connection connection, String number, String reviewReason,
                                                  Timestamp flaggedAt) throws SQLException {
        UUID actor = UUID.randomUUID();
        try (PreparedStatement statement = connection.prepareStatement("""
                insert into producer_consignment_settlements(
                    id,organization_id,company_id,branch_id,producer_id,settlement_number,cutoff_date,status,
                    gross_proceeds_amount,commission_amount,deductions_total,net_payable_amount,
                    review_reason,flagged_for_review_at,created_by_user_id,confirmed_by_user_id,confirmed_at,
                    reversed_by_user_id,reversed_at,reversal_reason,created_at,updated_at
                ) values (?,?,?,?,?,?,current_date,'REVERSED',0,0,0,0,?,?,?,?,now(),?,now(),'Synthetic reversal',now(),now())
                """)) {
            statement.setObject(1, UUID.randomUUID());
            statement.setObject(2, UUID.randomUUID());
            statement.setObject(3, UUID.randomUUID());
            statement.setObject(4, UUID.randomUUID());
            statement.setObject(5, UUID.randomUUID());
            statement.setString(6, number);
            statement.setString(7, reviewReason);
            statement.setTimestamp(8, flaggedAt);
            statement.setObject(9, actor);
            statement.setObject(10, actor);
            statement.setObject(11, actor);
            statement.executeUpdate();
        }
    }

    private static UUID insertAssessment(Connection connection, UUID notification, String hash) throws SQLException {
        UUID id = UUID.randomUUID();
        execute(connection, """
                insert into hks_rusum_assessments(
                    id,organization_id,account_id,kunye_allocation_id,outcome,review_reason,status,
                    created_at,updated_at,input_notification_id,input_evidence_hash
                ) values (?,?,?,?,'NEEDS_REVIEW','Synthetic review','ACTIVE',now(),now(),?,?)
                """, id, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), notification, hash);
        return id;
    }

    private static String nextReference(Connection connection, long sequenceValue) throws SQLException {
        execute(connection, "select setval('subscription_order_reference_seq', ?, false)", sequenceValue);
        return queryString(connection, "insert into phase1_reference_runtime default values returning order_reference");
    }

    private static String constraintDefinition(PostgreSQLContainer<?> container, String table, String constraint)
            throws Exception {
        return queryString(container, "select pg_get_constraintdef(oid) from pg_constraint where conrelid='public."
                + table + "'::regclass and conname='" + constraint + "'");
    }

    private static Connection connection(PostgreSQLContainer<?> container) throws SQLException {
        assertIsolatedContainer(container);
        return DriverManager.getConnection(container.getJdbcUrl(), container.getUsername(), container.getPassword());
    }

    private static int queryInt(PostgreSQLContainer<?> container, String sql) throws Exception {
        try (Connection connection = connection(container)) {
            return Integer.parseInt(queryString(connection, sql));
        }
    }

    private static String queryString(PostgreSQLContainer<?> container, String sql) throws Exception {
        try (Connection connection = connection(container)) {
            return queryString(connection, sql);
        }
    }

    private static List<String> queryStrings(PostgreSQLContainer<?> container, String sql) throws Exception {
        try (Connection connection = connection(container); Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery(sql)) {
            var values = new java.util.ArrayList<String>();
            while (result.next()) values.add(result.getString(1));
            return List.copyOf(values);
        }
    }

    private static String queryString(Connection connection, String sql) throws SQLException {
        try (Statement statement = connection.createStatement(); ResultSet result = statement.executeQuery(sql)) {
            assertThat(result.next()).isTrue();
            return result.getString(1);
        }
    }

    private static void execute(Connection connection, String sql, Object... parameters) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int index = 0; index < parameters.length; index++) statement.setObject(index + 1, parameters[index]);
            statement.execute();
        }
    }

    private static void expectSqlState(Connection connection, SqlAction action, String expectedState) throws SQLException {
        Savepoint savepoint = connection.setSavepoint();
        try {
            action.run();
            fail("Expected PostgreSQL SQLSTATE " + expectedState);
        } catch (SQLException exception) {
            assertThat(exception.getSQLState()).isEqualTo(expectedState);
        } finally {
            connection.rollback(savepoint);
        }
    }

    @FunctionalInterface
    private interface SqlAction {
        void run() throws SQLException;
    }
}
