package com.halerp.backend.releasereadiness;

import com.github.dockerjava.api.model.ExposedPort;
import com.github.dockerjava.api.model.PortBinding;
import com.github.dockerjava.api.model.Ports;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.images.builder.Transferable;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Raw PostgreSQL infrastructure only: this does not execute/certify the production PowerShell scripts. */
class PostgreSQLDisposableRestoreInfrastructureTests {
    private static final String ORG = "00000000-0000-0000-0000-000000000001";
    private static final String COMPANY = "00000000-0000-0000-0000-000000000002";
    private static final String PROBE = "00000000-0000-0000-0000-000000000005";

    @Test
    void rawDumpMutationReplacementAndRestorePreserveV59AndSyntheticRelationalFingerprint() throws Exception {
        String run = UUID.randomUUID().toString().replace("-", "");
        String database = "halerp_restore_drill_" + run;
        String name = "halerp-restore-drill-" + run;
        try (PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine")
                .withDatabaseName(database).withUsername("synthetic_restore_operator")
                .withPassword(UUID.randomUUID().toString()).withReuse(false)
                .withTmpFs(java.util.Map.of("/var/lib/postgresql/data", "rw"))
                .withCreateContainerCmdModifier(command -> {
                    command.withName(name);
                    command.getHostConfig().withPortBindings(new PortBinding(
                            Ports.Binding.bindIpAndPort("127.0.0.1", 0), new ExposedPort(5432)));
                })) {
            postgres.start(); // Fail closed: every connection below derives solely from this fresh container.
            URI uri = URI.create(postgres.getJdbcUrl().substring("jdbc:".length()));
            assertThat(uri.getHost()).isIn("localhost", "127.0.0.1");
            assertThat(uri.getPort()).isEqualTo(postgres.getMappedPort(5432));
            assertThat(uri.getPath()).isEqualTo("/" + database);
            assertThat(postgres.getContainerInfo().getName()).isEqualTo("/" + name);
            assertThat(postgres.getContainerInfo().getNetworkSettings().getPorts()
                    .getBindings().get(new ExposedPort(5432))[0].getHostIp()).isEqualTo("127.0.0.1");
            assertThat(postgres.getContainerInfo().getHostConfig().getBinds()).isNullOrEmpty();
            String version = query(postgres, "show server_version");
            assertThat(version).startsWith("17.");
            System.out.printf("RAW_DRILL_CONTAINER name=%s id=%s image=postgres:17-alpine version=%s database=%s loopback=true tmpfs=true%n",
                    name, postgres.getContainerId(), version, database);

            Flyway flyway = Flyway.configure()
                    .dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
                    .locations("classpath:db/migration").schemas("public").defaultSchema("public")
                    .validateOnMigrate(true).cleanDisabled(true).load();
            flyway.migrate();
            verifySchema(postgres, flyway);
            createSyntheticData(postgres);
            String before = fingerprint(postgres);
            assertThat(query(postgres, "select count(*) from organizations")).isEqualTo("1");
            assertThat(query(postgres, "select count(*) from companies")).isEqualTo("1");
            assertThat(query(postgres, "select count(*) from branches")).isEqualTo("2");
            assertThat(query(postgres, "select order_reference from restore_drill_reference_probe"))
                    .isEqualTo("HAL-SIP-000001");
            System.out.println("RAW_DRILL_BACKUP_STATE " + before);

            String archive = "/tmp/halerp-synthetic-" + run + ".dump";
            String manifest = "/tmp/halerp-synthetic-" + run + ".raw-infrastructure.json";
            assertThat(tool(postgres, "pg_dump", "--version")).contains("17.");
            assertThat(tool(postgres, "pg_restore", "--version")).contains("17.");
            tool(postgres, "pg_dump", "--username=" + postgres.getUsername(), "--dbname=" + database,
                    "--format=custom", "--compress=9", "--no-password", "--file=" + archive);
            assertThat(tool(postgres, "pg_restore", "--list", archive)).contains("organizations", "branches",
                    "flyway_schema_history", "subscription_order_reference_seq");
            String bytes = tool(postgres, "stat", "-c", "%s", archive).trim();
            assertThat(Long.parseLong(bytes)).isPositive();
            String hash = tool(postgres, "sha256sum", archive).split("\\s+")[0];
            assertThat(hash).matches("[a-f0-9]{64}");
            // A separately labelled raw manifest, not a claim about Backup-HalErp.ps1 JSON metadata.
            String metadata = "{\"scope\":\"RAW_INFRASTRUCTURE_ONLY\",\"database\":\"" + database
                    + "\",\"schemaVersion\":\"59\",\"bytes\":" + bytes + ",\"sha256\":\"" + hash
                    + "\",\"dataFingerprint\":" + before + "}";
            postgres.copyFileToContainer(Transferable.of(metadata.getBytes(StandardCharsets.UTF_8)), manifest);
            assertThat(tool(postgres, "cat", manifest)).isEqualTo(metadata);
            System.out.printf("RAW_DRILL_ARCHIVE bytes=%s sha256=%s raw_manifest_verified=true%n", bytes, hash);

            try (Connection connection = connection(postgres)) {
                execute(connection, "update organizations set name='SYNTHETIC POST-BACKUP MUTATION' where id='" + ORG + "'");
                execute(connection, "delete from branches where code='SYNTHETIC-B'");
                execute(connection, "insert into branches(id,company_id,name,code,city,created_at,updated_at) values "
                        + "('00000000-0000-0000-0000-000000000099','" + COMPANY
                        + "','SYNTHETIC MUTATION BRANCH','SYNTHETIC-MUTATION','Synthetic City',now(),now())");
            }
            String mutated = fingerprint(postgres);
            assertThat(mutated).isNotEqualTo(before);
            System.out.println("RAW_DRILL_MUTATED_STATE " + mutated);
            assertThat(tool(postgres, "sha256sum", archive).split("\\s+")[0]).isEqualTo(hash);
            assertThat(tool(postgres, "cat", manifest)).isEqualTo(metadata);

            // Only this exact, uniquely named database inside the fresh container can be replaced.
            assertThat(database).isEqualTo(postgres.getDatabaseName()).startsWith("halerp_restore_drill_");
            System.out.println("RAW_DRILL_DESTRUCTIVE_BOUNDARY target=" + database + " attempts=1");
            tool(postgres, "dropdb", "--username=" + postgres.getUsername(), "--force", "--no-password", database);
            tool(postgres, "createdb", "--username=" + postgres.getUsername(), "--no-password", database);
            tool(postgres, "pg_restore", "--username=" + postgres.getUsername(), "--dbname=" + database,
                    "--no-password", "--exit-on-error", "--no-owner", "--no-privileges", archive);

            verifySchema(postgres, flyway);
            assertThat(fingerprint(postgres)).isEqualTo(before);
            assertThat(query(postgres, "select count(*) from organizations where name='SYNTHETIC POST-BACKUP MUTATION'"))
                    .isEqualTo("0");
            assertThat(query(postgres, "select count(*) from branches where code='SYNTHETIC-MUTATION'"))
                    .isEqualTo("0");
            assertThat(query(postgres, "select count(*) from branches b join companies c on c.id=b.company_id "
                    + "join organizations o on o.id=c.organization_id where o.id='" + ORG + "'"))
                    .isEqualTo("2");
            verifyRestoredConstraintsAndReferenceGenerator(postgres);
            assertThat(fingerprint(postgres)).isEqualTo(before);
            assertThat(tool(postgres, "sha256sum", archive).split("\\s+")[0]).isEqualTo(hash);
            assertThat(tool(postgres, "cat", manifest)).isEqualTo(metadata);
            System.out.println("RAW_DRILL_RESTORED_STATE " + fingerprint(postgres));
            System.out.println("POSTGRESQL_DISPOSABLE_RESTORE_INFRASTRUCTURE = PASS; production_scripts_executed=false; restore_attempts=1; rollback_restore=false");
        } // Container and its tmpfs-only synthetic archives/data are removed, including on assertion failure.
    }

    private void createSyntheticData(PostgreSQLContainer<?> postgres) throws Exception {
        try (Connection connection = connection(postgres)) {
            connection.setAutoCommit(false);
            execute(connection, "insert into organizations(id,name,code,created_at,updated_at) values ('" + ORG
                    + "','SYNTHETIC RESTORE ORGANIZATION','SYNTHETIC-RESTORE',now(),now())");
            execute(connection, "insert into companies(id,organization_id,name,created_at,updated_at) values ('" + COMPANY
                    + "','" + ORG + "','SYNTHETIC RESTORE COMPANY',now(),now())");
            for (int index = 3; index <= 4; index++) {
                String code = index == 3 ? "SYNTHETIC-A" : "SYNTHETIC-B";
                execute(connection, "insert into branches(id,company_id,name,code,city,created_at,updated_at) values "
                        + "('00000000-0000-0000-0000-00000000000" + index + "','" + COMPANY
                        + "','SYNTHETIC RESTORE BRANCH " + index + "','" + code + "','Synthetic City',now(),now())");
            }
            // The same production-trigger probe approach used by the prepared migration runtime suite.
            execute(connection, "create table restore_drill_reference_probe(id uuid primary key, "
                    + "organization_id uuid not null references organizations(id), order_reference varchar(40) unique)");
            execute(connection, "create trigger restore_drill_reference_trigger before insert or update "
                    + "on restore_drill_reference_probe for each row execute function assign_and_protect_subscription_order_reference()");
            execute(connection, "insert into restore_drill_reference_probe(id,organization_id) values ('" + PROBE + "','" + ORG + "')");
            connection.commit();
        }
    }

    private void verifySchema(PostgreSQLContainer<?> postgres, Flyway flyway) throws Exception {
        flyway.validate();
        assertThat(flyway.info().current().getVersion().getVersion()).isEqualTo("59");
        assertThat(flyway.info().pending()).isEmpty();
        assertThat(query(postgres, "select count(*) from public.flyway_schema_history where success")).isEqualTo("59");
        assertThat(query(postgres, "select count(*) from public.flyway_schema_history where not success")).isEqualTo("0");
        assertThat(query(postgres, "select current_database()")).isEqualTo(postgres.getDatabaseName());
        assertThat(query(postgres, "show session_replication_role")).isEqualTo("origin");
    }

    private void verifyRestoredConstraintsAndReferenceGenerator(PostgreSQLContainer<?> postgres) throws Exception {
        try (Connection connection = connection(postgres)) {
            connection.setAutoCommit(false);
            assertThatThrownBy(() -> execute(connection, "delete from companies where id='" + COMPANY + "'"))
                    .isInstanceOf(SQLException.class).extracting(error -> ((SQLException) error).getSQLState())
                    .isEqualTo("23503");
            connection.rollback();
            execute(connection, "create temp table restored_reference_probe(order_reference varchar(40))");
            execute(connection, "create trigger restored_reference_probe_trigger before insert or update "
                    + "on restored_reference_probe for each row execute function assign_and_protect_subscription_order_reference()");
            execute(connection, "insert into restored_reference_probe default values");
            try (var statement = connection.createStatement(); var result = statement.executeQuery(
                    "select order_reference from restored_reference_probe")) {
                assertThat(result.next()).isTrue();
                assertThat(result.getString(1)).isEqualTo("HAL-SIP-000002");
            }
            connection.rollback(); // Remove only temporary verification rows, never perform a rollback restore.
            // PostgreSQL sequences are nontransactional; return this disposable probe to its proven recovery point.
            execute(connection, "select setval('subscription_order_reference_seq', 1, true)");
        }
    }

    private String fingerprint(PostgreSQLContainer<?> postgres) throws Exception {
        return query(postgres, """
                select jsonb_build_object(
                  'organizations', (select count(*) from organizations),
                  'companies', (select count(*) from companies),
                  'branches', (select count(*) from branches),
                  'references', (select count(*) from restore_drill_reference_probe),
                  'organizationDigest', (select md5(string_agg(concat_ws('|',id,code,name,active),'|' order by id)) from organizations),
                  'companyDigest', (select md5(string_agg(concat_ws('|',id,organization_id,name,active),'|' order by id)) from companies),
                  'branchDigest', (select md5(string_agg(concat_ws('|',id,company_id,code,name,city,active,operating_mode_policy,default_business_mode),'|' order by id)) from branches),
                  'referenceDigest', (select md5(string_agg(concat_ws('|',id,organization_id,order_reference),'|' order by id)) from restore_drill_reference_probe),
                  'flywayDigest', (select md5(string_agg(concat_ws('|',version,checksum,success),'|' order by installed_rank)) from public.flyway_schema_history),
                  'referenceSequence', (select last_value from subscription_order_reference_seq),
                  'referenceSequenceCalled', (select is_called from subscription_order_reference_seq)
                )::text
                """);
    }

    private Connection connection(PostgreSQLContainer<?> postgres) throws SQLException {
        return DriverManager.getConnection(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
    }

    private String query(PostgreSQLContainer<?> postgres, String sql) throws Exception {
        try (Connection connection = connection(postgres); var statement = connection.createStatement();
             var result = statement.executeQuery(sql)) {
            assertThat(result.next()).isTrue();
            return result.getString(1);
        }
    }

    private void execute(Connection connection, String sql) throws SQLException {
        try (var statement = connection.createStatement()) { statement.execute(sql); }
    }

    private String tool(PostgreSQLContainer<?> postgres, String... arguments) throws Exception {
        var result = postgres.execInContainer(arguments);
        assertThat(result.getExitCode()).as("Raw tool %s: %s", arguments[0], result.getStderr()).isZero();
        return result.getStdout();
    }
}
