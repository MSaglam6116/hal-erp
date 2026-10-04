package com.halerp.backend.onboarding.application;

import com.halerp.backend.BackendApplication;
import com.halerp.backend.customer.api.dto.CreateCustomerRequest;
import com.halerp.backend.customer.application.CustomerService;
import com.halerp.backend.onboarding.domain.ImportBatchStatus;
import com.halerp.backend.onboarding.domain.ImportType;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.organization.persistence.OrganizationRepository;
import com.halerp.backend.shared.security.AuthenticatedUserPrincipal;
import com.halerp.backend.user.domain.AppUser;
import com.halerp.backend.user.domain.UserRole;
import com.halerp.backend.user.persistence.AppUserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;

/** Real service transactions; deliberately no transaction around either test. */
@SpringBootTest(classes = BackendApplication.class)
class ImportRecoveryPostgresTests {
    private static final int TOTAL = 205;
    private static final String FAILURE = "Synthetic failure after writes in the second chunk";

    @Autowired ImportBatchService batches;
    @Autowired ImportLifecycleService lifecycle;
    @Autowired ImportChunkService chunks;
    @Autowired ImportCoordinator coordinator;
    @Autowired OrganizationRepository organizations;
    @Autowired AppUserRepository users;
    @Autowired PlatformTransactionManager transactionManager;
    @Autowired DataSource dataSource;
    @Autowired JdbcTemplate jdbc;
    @Autowired Environment environment;
    @MockitoSpyBean CustomerService customers;

    private TransactionTemplate transactions;
    private Actor actor;

    @BeforeEach
    void createCommittedSyntheticActorInIsolatedDatabase() {
        assertThat(Arrays.asList(environment.getActiveProfiles())).contains("test");
        assertThat(environment.getProperty("halerp.test-database.isolated", Boolean.class)).isTrue();
        assertThat(environment.getProperty("halerp.test-database.instance-id")).isNotBlank();
        assertThat(environment.getProperty("spring.datasource.url"))
                .isEqualTo(environment.getProperty("spring.flyway.url"));
        assertThat(jdbc.queryForObject("select current_database()", String.class)).isEqualTo("halerp_test");
        assertThat(jdbc.queryForObject("show server_version", String.class)).startsWith("17.");
        for (String flag : List.of("halerp.einvoice.transport.enabled", "halerp.hks.transport.enabled",
                "halerp.hks.write.dispatch-enabled", "halerp.hks.write.scheduling-enabled")) {
            assertThat(environment.getProperty(flag, Boolean.class)).as(flag).isFalse();
        }
        transactions = new TransactionTemplate(transactionManager);
        actor = transactions.execute(status -> {
            Organization organization = organizations.saveAndFlush(
                    new Organization("Synthetic import recovery", "IMPREC-" + UUID.randomUUID()));
            AppUser user = users.saveAndFlush(new AppUser(organization, "recovery-" + UUID.randomUUID(), null,
                    "not-a-runtime-credential", "Synthetic", "Tester", Set.of(UserRole.ORG_ADMIN)));
            return new Actor(organization.getId(), user.getId(), user.getUsername());
        });
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                new AuthenticatedUserPrincipal(actor.userId(), actor.organizationId(), actor.username(),
                        Set.of(UserRole.ORG_ADMIN)), null, Set.of()));
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void failedBatchResumesCommittedChunksAndReconcilesProgressWithoutDuplicates() {
        recoverSameBatch(ImportBatchStatus.FAILED);
    }

    @Test
    void interruptedImportingBatchResumesCommittedChunksAndReconcilesProgressWithoutDuplicates() {
        recoverSameBatch(ImportBatchStatus.IMPORTING);
    }

    @Test
    void invalidCustomerTypePersistsSafeRowValidationAndCannotCreateAnyCustomer() {
        var uploaded = batches.upload(ImportType.CUSTOMER, null, new MockMultipartFile(
                "file", "synthetic-invalid-type.csv", "text/csv",
                "type;name\nPERSON;Synthetic invalid person\n".getBytes(StandardCharsets.UTF_8)));
        assertThat(uploaded.validRowCount()).isZero();
        assertThat(uploaded.invalidRowCount()).isEqualTo(1);
        var row = batches.rows(uploaded.id(), 0, 25).content().getFirst();
        assertThat(row.result()).isEqualTo(com.halerp.backend.onboarding.domain.ImportRowResult.INVALID);
        assertThat(row.message()).contains("type", "PERSON", "Bireysel", "COMPANY")
                .doesNotContain("No enum constant", "com.halerp", "CustomerType");
        assertThat(row.importedEntityId()).isNull();
        assertThatThrownBy(() -> coordinator.confirm(uploaded.id())).isInstanceOf(OnboardingImportException.class);
        try (var connection = dataSource.getConnection()) {
            var fresh = new JdbcTemplate(new SingleConnectionDataSource(connection, true));
            assertThat(fresh.queryForObject("select count(*) from customers where organization_id=?",
                    Integer.class, actor.organizationId())).isZero();
            assertThat(fresh.queryForObject("select count(*) from import_rows where batch_id=? and imported_entity_id is not null",
                    Integer.class, uploaded.id())).isZero();
        } catch (SQLException exception) { throw new AssertionError(exception); }
    }

    private void recoverSameBatch(ImportBatchStatus resumableState) {
        String prefix = "Synthetic-" + UUID.randomUUID() + "-";
        StringBuilder csv = new StringBuilder("type;name\n");
        for (int index = 1; index <= TOTAL; index++) csv.append("COMPANY;").append(prefix).append(index).append('\n');
        var uploaded = batches.upload(ImportType.CUSTOMER, null, new MockMultipartFile(
                "file", "synthetic-customers.csv", "text/csv", csv.toString().getBytes(StandardCharsets.UTF_8)));
        UUID batchId = uploaded.id();
        assertThat(uploaded.status()).isEqualTo(ImportBatchStatus.READY);
        assertThat(uploaded.validRowCount()).isEqualTo(TOTAL);
        Snapshot staged = observe(batchId);
        assertProgress(staged, batchId, ImportBatchStatus.READY, 0);
        assertThat(lifecycle.begin(batchId).completed()).isFalse();

        // REQUIRES_NEW must commit even when its caller's transaction is rolled back.
        transactions.executeWithoutResult(outer -> {
            int outerPid = jdbc.queryForObject("select pg_backend_pid()", Integer.class);
            assertThat(chunks.processNext(batchId)).isEqualTo(100);
            Snapshot committed = observe(batchId);
            assertThat(committed.connectionPid()).isNotEqualTo(outerPid);
            assertProgress(committed, batchId, ImportBatchStatus.IMPORTING, 100);
            outer.setRollbackOnly();
        });
        Snapshot firstCommit = observe(batchId);
        assertProgress(firstCommit, batchId, ImportBatchStatus.IMPORTING, 100);

        // A stale header is not a resume cursor. Recovery must reconcile persisted row truth.
        transactions.executeWithoutResult(status -> assertThat(jdbc.update(
                "update import_batches set imported_row_count = 0 where id = ?", batchId)).isEqualTo(1));
        assertThat(observe(batchId).importedCount()).isZero();

        AtomicBoolean failOnce = new AtomicBoolean(true);
        doAnswer(invocation -> {
            Object response = invocation.callRealMethod(); // Persist and flush the real customer and audit first.
            if (failOnce.getAndSet(false)) {
                assertThat(jdbc.queryForObject("select count(*) from customers where organization_id = ?",
                        Integer.class, actor.organizationId())).isEqualTo(102);
                int writerPid = jdbc.queryForObject("select pg_backend_pid()", Integer.class);
                Snapshot concurrentReader = observe(batchId);
                assertThat(concurrentReader.connectionPid()).isNotEqualTo(writerPid);
                assertThat(concurrentReader.customerCount()).isEqualTo(100);
                assertThat(concurrentReader.rows()).isEqualTo(firstCommit.rows());
                throw new OnboardingImportException(FAILURE);
            }
            return response;
        }).when(customers).create(eq(actor.organizationId()), argThat(
                (CreateCustomerRequest request) -> request.name().equals(prefix + 102)));

        if (resumableState == ImportBatchStatus.FAILED) {
            assertThatThrownBy(() -> coordinator.confirm(batchId))
                    .isInstanceOf(OnboardingImportException.class).hasMessage(FAILURE);
        } else {
            // Interrupt before coordinator failure handling: the durable status remains IMPORTING.
            assertThatThrownBy(() -> chunks.processNext(batchId))
                    .isInstanceOf(OnboardingImportException.class).hasMessage(FAILURE);
        }
        Snapshot afterFailure = observe(batchId);
        assertThat(afterFailure.status()).isEqualTo(resumableState.name());
        assertThat(afterFailure.rows()).isEqualTo(firstCommit.rows());
        assertThat(afterFailure.customerCount()).isEqualTo(100);
        assertThat(afterFailure.customerCreateAudits()).isEqualTo(100);
        assertThat(afterFailure.completionAudits()).isZero();
        if (resumableState == ImportBatchStatus.FAILED) {
            assertProgress(afterFailure, batchId, resumableState, 100);
            assertThat(afterFailure.failureMessage()).isEqualTo(FAILURE);
        } else {
            assertThat(afterFailure.importedCount()).isZero(); // Deliberately stale; row truth still has 100.
            assertThat(afterFailure.failureMessage()).isNull();
        }

        var completed = coordinator.confirm(batchId);
        assertThat(completed.id()).isEqualTo(batchId);
        assertThat(completed.status()).isEqualTo(ImportBatchStatus.COMPLETED);
        assertThat(completed.createdByUserId()).isEqualTo(actor.userId());
        assertThat(completed.createdByUsername()).isEqualTo(actor.username());
        assertThat(completed.totalRowCount()).isEqualTo(TOTAL);
        assertThat(completed.importedRowCount()).isEqualTo(TOTAL);
        assertThat(completed.skippedRowCount()).isZero();
        assertThat(completed.failureMessage()).isNull();
        assertThat(completed.completedAt()).isNotNull();
        Snapshot recovered = observe(batchId);
        assertProgress(recovered, batchId, ImportBatchStatus.COMPLETED, TOTAL);
        assertThat(recovered.rows().subList(0, 100)).isEqualTo(firstCommit.rows().subList(0, 100));
        assertThat(recovered.rows()).extracting(RowState::id).containsExactlyElementsOf(
                staged.rows().stream().map(RowState::id).toList());
        assertThat(recovered.rows()).extracting(RowState::importedEntityId).doesNotHaveDuplicates();
        assertThat(recovered.completionAudits()).isEqualTo(1);

        var persistedCompletion = batches.get(batchId);
        assertThat(persistedCompletion.completedAt()).isEqualTo(recovered.completedAt());
        assertThat(coordinator.confirm(batchId)).isEqualTo(persistedCompletion);
        assertThat(lifecycle.complete(batchId)).isEqualTo(persistedCompletion);
        assertThat(lifecycle.begin(batchId).completed()).isTrue();
        assertThat(chunks.processNext(batchId)).isZero();
        Snapshot retried = observe(batchId);
        assertProgress(retried, batchId, ImportBatchStatus.COMPLETED, TOTAL);
        assertThat(retried.rows()).isEqualTo(recovered.rows());
        assertThat(retried.completedAt()).isEqualTo(recovered.completedAt());
        assertThat(retried.completionAudits()).isEqualTo(1);
    }

    private void assertProgress(Snapshot state, UUID batchId, ImportBatchStatus status, int processed) {
        assertThat(state.batchId()).isEqualTo(batchId);
        assertThat(state.status()).isEqualTo(status.name());
        assertThat(state.totalCount()).isEqualTo(TOTAL);
        assertThat(state.importedCount()).isEqualTo(processed);
        assertThat(state.skippedCount()).isZero();
        assertThat(state.batchCount()).isEqualTo(1);
        assertThat(state.customerCount()).isEqualTo(processed);
        assertThat(state.linkedCustomers()).isEqualTo(processed);
        assertThat(state.customerCreateAudits()).isEqualTo(processed);
        assertThat(state.rows()).hasSize(TOTAL);
        assertThat(state.rows()).extracting(RowState::id).doesNotHaveDuplicates();
        for (int index = 0; index < TOTAL; index++) {
            RowState row = state.rows().get(index);
            assertThat(row.rowNumber()).isEqualTo(index + 2);
            assertThat(row.result()).isEqualTo(index < processed ? "IMPORTED" : "VALID");
            if (index < processed) {
                assertThat(row.importedEntityId()).isNotNull();
                assertThat(row.importedAt()).isNotNull();
            } else {
                assertThat(row.importedEntityId()).isNull();
                assertThat(row.importedAt()).isNull();
            }
        }
    }

    /** Borrow a separate connection directly, bypassing all service persistence contexts. */
    private Snapshot observe(UUID batchId) {
        try (var connection = dataSource.getConnection()) {
            connection.setReadOnly(true);
            connection.setAutoCommit(false);
            JdbcTemplate reader = new JdbcTemplate(new SingleConnectionDataSource(connection, true));
            int pid = reader.queryForObject("select pg_backend_pid()", Integer.class);
            List<RowState> rows = reader.query("""
                    select id, row_number, result, imported_entity_id, imported_at
                    from import_rows where batch_id = ? order by row_number
                    """, (rs, number) -> new RowState(rs.getObject("id", UUID.class), rs.getInt("row_number"),
                    rs.getString("result"), rs.getObject("imported_entity_id", UUID.class),
                    rs.getTimestamp("imported_at") == null ? null : rs.getTimestamp("imported_at").toInstant()), batchId);
            int customerCount = reader.queryForObject("select count(*) from customers where organization_id = ?",
                    Integer.class, actor.organizationId());
            int linked = reader.queryForObject("""
                    select count(*) from import_rows r join customers c on c.id = r.imported_entity_id
                    where r.batch_id = ? and c.organization_id = ? and r.result = 'IMPORTED'
                      and c.name = r.normalized_data ->> 'name'
                    """, Integer.class, batchId, actor.organizationId());
            int createAudits = reader.queryForObject("""
                    select count(*) from audit_events where organization_id = ?
                      and entity_type = 'CUSTOMER' and action = 'CREATE'
                    """, Integer.class, actor.organizationId());
            int completionAudits = reader.queryForObject("""
                    select count(*) from audit_events where entity_id = ?
                      and entity_type = 'IMPORT_BATCH' and action = 'IMPORT'
                    """, Integer.class, batchId);
            int batchCount = reader.queryForObject("select count(*) from import_batches where organization_id = ?",
                    Integer.class, actor.organizationId());
            Snapshot result = reader.queryForObject("""
                    select id, status, total_row_count, imported_row_count, skipped_row_count,
                           failure_message, completed_at from import_batches where id = ?
                    """, (rs, number) -> new Snapshot(rs.getObject("id", UUID.class), rs.getString("status"),
                    rs.getInt("total_row_count"), rs.getInt("imported_row_count"), rs.getInt("skipped_row_count"),
                    rs.getString("failure_message"), rs.getTimestamp("completed_at") == null ? null
                    : rs.getTimestamp("completed_at").toInstant(), rows, customerCount, linked,
                    createAudits, completionAudits, batchCount, pid), batchId);
            connection.commit();
            return result;
        } catch (SQLException exception) {
            throw new IllegalStateException("Could not observe isolated import transactions", exception);
        }
    }

    private record Actor(UUID organizationId, UUID userId, String username) {}
    private record RowState(UUID id, int rowNumber, String result, UUID importedEntityId, Instant importedAt) {}
    private record Snapshot(UUID batchId, String status, int totalCount, int importedCount, int skippedCount,
                            String failureMessage, Instant completedAt, List<RowState> rows, int customerCount,
                            int linkedCustomers, int customerCreateAudits, int completionAudits,
                            int batchCount, int connectionPid) {}
}
