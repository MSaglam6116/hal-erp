package com.halerp.backend.masterdata;

import com.halerp.backend.customer.application.CustomerService;
import com.halerp.backend.customer.api.dto.UpdateCustomerRequest;
import com.halerp.backend.customer.domain.*;
import com.halerp.backend.customer.persistence.CustomerRepository;
import com.halerp.backend.producer.application.ProducerService;
import com.halerp.backend.producer.api.dto.UpdateProducerRequest;
import com.halerp.backend.producer.domain.*;
import com.halerp.backend.producer.persistence.ProducerRepository;
import com.halerp.backend.product.application.*;
import com.halerp.backend.product.api.dto.UpdateProductRequest;
import com.halerp.backend.product.domain.Product;
import com.halerp.backend.product.persistence.ProductRepository;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.organization.persistence.OrganizationRepository;
import com.halerp.backend.shared.domain.UnitOfMeasure;
import com.halerp.backend.shared.security.AuthenticatedUserPrincipal;
import com.halerp.backend.user.domain.*;
import com.halerp.backend.user.persistence.AppUserRepository;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.support.TransactionTemplate;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Real service/JPA transactions, no ambient test transaction, authoritative committed reads. */
@SpringBootTest
class ZipMasterDataPostgresTests {
    @Autowired OrganizationRepository organizations;
    @Autowired AppUserRepository users;
    @MockitoSpyBean CustomerRepository customers;
    @MockitoSpyBean ProducerRepository producers;
    @MockitoSpyBean ProductRepository products;
    @Autowired CustomerService customerService;
    @Autowired ProducerService producerService;
    @Autowired ProductService productService;
    @Autowired OfficialCatalogService officialCatalog;
    @Autowired com.halerp.backend.audit.application.AuditService audit;
    @Autowired com.halerp.backend.shared.security.CurrentUser current;
    @Autowired JdbcTemplate jdbc;
    @Autowired TransactionTemplate transactions;
    @Autowired jakarta.persistence.EntityManager em;
    static final Path files = Path.of("target", "zip-media-tests-" + UUID.randomUUID()).toAbsolutePath().normalize();
    UUID org, actor, customer, producer, product;
    @Autowired ProductMediaService media;
    volatile CountDownLatch unlockedRead, detailCommitted;
    boolean lastRaceBlocked;

    @DynamicPropertySource static void mediaDirectory(DynamicPropertyRegistry properties) {
        properties.add("halerp.product-media.directory", files::toString);
    }
    @AfterAll static void removeSyntheticMedia() throws Exception {
        if (!files.startsWith(Path.of("target").toAbsolutePath().normalize())) throw new IllegalStateException("Unsafe test path");
        if (Files.exists(files)) try (var paths = Files.walk(files)) {
            for (var path : paths.sorted(Comparator.reverseOrder()).toList()) Files.delete(path);
        }
    }

    @BeforeEach void fixture() {
        transactions.executeWithoutResult(s -> {
            var organization = organizations.saveAndFlush(new Organization("ZIP synthetic", "ZIP-" + UUID.randomUUID())); org = organization.getId();
            actor = users.saveAndFlush(new AppUser(organization, "zip-" + org, null, "synthetic-unused", "ZIP", "Tester", Set.of(UserRole.ORG_ADMIN))).getId();
            customer = customers.saveAndFlush(new Customer(organization, CustomerType.COMPANY, "Old customer", null, null, null, null, null, null, null, null)).getId();
            producer = producers.saveAndFlush(new Producer(organization, ProducerType.COMPANY, "Old producer", null, null, null, null, null, null, null, null)).getId();
            product = products.saveAndFlush(new Product(organization, "ZIP", "Old product", null, UnitOfMeasure.KG)).getId();
        });
        authenticate();
    }
    @AfterEach void clear() { SecurityContextHolder.clearContext(); reset(customers, producers, products); }
    private void authenticate() { var p = new AuthenticatedUserPrincipal(actor, org, "zip-" + org, Set.of(UserRole.ORG_ADMIN)); SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(p, null, List.of())); }
    private MockMultipartFile png(int marker) { return new MockMultipartFile("file", "synthetic.png", "image/png", new byte[]{(byte)137,80,78,71,13,10,26,10,(byte)marker}); }
    private void replace(int marker) { transactions.executeWithoutResult(s -> media.replace(product, png(marker))); }

    @Test void customerActiveVersusDetailPreservesBothCommittedChanges() throws Exception {
        intercept(customers, customer);
        race(() -> customerService.update(customer, new UpdateCustomerRequest("New customer", null, null, null, "New city", null, null)), () -> customerService.updateActive(customer, false));
        committed("customers", customer, "New customer"); transitionAudit("CUSTOMER", customer, false);
    }
    @Test void producerActiveVersusDetailPreservesBothCommittedChanges() throws Exception {
        intercept(producers, producer);
        race(() -> producerService.update(producer, new UpdateProducerRequest("New producer", null, null, null, "New city", null, null)), () -> producerService.updateActive(producer, false));
        committed("producers", producer, "New producer"); transitionAudit("PRODUCER", producer, false);
    }
    @Test void productActiveVersusDetailPreservesBothCommittedChanges() throws Exception {
        intercept(products, product);
        race(() -> productService.update(product, new UpdateProductRequest("New product", null, UnitOfMeasure.KG)), () -> productService.updateActive(product, false));
        committed("products", product, "New product");
    }
    @Test void officialCatalogActivationLocksBeforeLoadingProductIntoPersistenceContext() throws Exception {
        UUID variant=jdbc.queryForObject("select v.id from official_product_variants v join official_products p on p.id=v.product_id where v.notification_unit='Kg' and v.active and p.active order by v.id limit 1",UUID.class);
        jdbc.update("update products set official_variant_id=? where id=?",variant,product);
        unlockedRead=new CountDownLatch(1);detailCommitted=new CountDownLatch(1);
        doAnswer(inv -> {
            var value=Optional.of(em.find(Product.class,product));
            if(Thread.currentThread().getName().equals("zip-second")){unlockedRead.countDown();await(detailCommitted);}
            return value;
        }).when(products).findByOrganizationIdAndOfficialVariantId(org,variant);
        race(() -> productService.update(product,new UpdateProductRequest("New product",null,UnitOfMeasure.KG)), () -> officialCatalog.configure(org,variant,false),false);
        committed("products",product,"New product");
        assertThat(lastRaceBlocked).isTrue();
    }
    @Test void productMediaVersusDetailPreservesDetailsAndFileOwnership() throws Exception {
        intercept(products, product);
        race(() -> productService.update(product, new UpdateProductRequest("New product", null, UnitOfMeasure.KG)), () -> media.replace(product, png(2)));
        assertThat(jdbc.queryForObject("select name from products where id=?", String.class, product)).isEqualTo("New product"); mediaIntegrity(2);
    }
    @Test void concurrentMediaReplacementsLeaveOnlyCommittedWinningFile() throws Exception {
        replace(0); intercept(products, product);
        race(() -> media.replace(product, png(1)), () -> media.replace(product, png(2)));
        mediaIntegrity(2);
    }
    @Test void mediaRemoveVersusReplaceLeavesNoOrphan() throws Exception {
        replace(0); intercept(products, product);
        race(() -> media.replace(product, png(1)), () -> media.remove(product));
        assertThat(jdbc.queryForObject("select image_file_name from products where id=?", String.class, product)).isNull();
        try (var paths = Files.list(files.resolve(org.toString()))) { assertThat(paths.toList()).isEmpty(); }
    }
    private void committed(String table, UUID id, String name) {
        var value = jdbc.queryForMap("select name,active from " + table + " where id=?", id);
        assertThat(value.get("name")).isEqualTo(name); assertThat(value.get("active")).isEqualTo(false);
        if (!table.equals("products")) assertThat(jdbc.queryForObject("select city from " + table + " where id=?", String.class, id)).isEqualTo("New city");
    }
    private void mediaIntegrity(int marker) throws Exception {
        String name = jdbc.queryForObject("select image_file_name from products where id=?", String.class, product);
        Path directory = files.resolve(org.toString());
        assertThat(Files.readAllBytes(directory.resolve(name))).isEqualTo(png(marker).getBytes());
        try (var paths = Files.list(directory)) { assertThat(paths.map(p -> p.getFileName().toString()).toList()).containsExactly(name); }
    }
    private <T> void intercept(org.springframework.data.jpa.repository.JpaRepository<T,UUID> repository, UUID id) {
        unlockedRead = new CountDownLatch(1); detailCommitted = new CountDownLatch(1);
        // On original HEAD an unlocked writer reads the old snapshot, then resumes after detail commit.
        // Fixed writers never reach this hook: pg_blocking_pids proves they wait at SELECT FOR UPDATE.
        Class<?> entity = repository == customers ? Customer.class : repository == producers ? Producer.class : Product.class;
        doAnswer(inv -> { Object value = Optional.ofNullable(em.find(entity, id)); if (Thread.currentThread().getName().equals("zip-second")) { unlockedRead.countDown(); await(detailCommitted); } return value; }).when(repository).findById(id);
    }
    private void race(Runnable detail, Runnable second) throws Exception {
        race(detail,second,true);
    }
    private void race(Runnable detail, Runnable second, boolean requireCanonicalLock) throws Exception {
        CountDownLatch locked = new CountDownLatch(1), release = new CountDownLatch(1), secondStarted = new CountDownLatch(1);
        AtomicInteger firstPid = new AtomicInteger(), secondPid = new AtomicInteger();
        try (var workers = Executors.newFixedThreadPool(2)) {
            var left = workers.submit(() -> { authenticate(); try { transactions.executeWithoutResult(s -> { firstPid.set(pid()); detail.run(); locked.countDown(); await(release); }); } finally { detailCommitted.countDown(); SecurityContextHolder.clearContext(); } });
            try {
                if (!locked.await(10, TimeUnit.SECONDS)) { release.countDown(); left.get(1, TimeUnit.SECONDS); throw new AssertionError("first writer did not reach latch"); }
                var right = workers.submit(() -> { Thread.currentThread().setName("zip-second"); authenticate(); try { transactions.executeWithoutResult(s -> { secondPid.set(pid()); secondStarted.countDown(); second.run(); }); } finally { SecurityContextHolder.clearContext(); } });
                assertThat(secondStarted.await(10, TimeUnit.SECONDS)).isTrue();
                long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10); boolean blocked = false;
                while (System.nanoTime() < deadline && unlockedRead.getCount() != 0 && !right.isDone()) {
                    blocked = Boolean.TRUE.equals(jdbc.queryForObject("select ? = any(pg_blocking_pids(?))", Boolean.class, firstPid.get(), secondPid.get()));
                    if (blocked) break;
                }
                if (right.isDone()) right.get(1, TimeUnit.SECONDS);
                assertThat(blocked || unlockedRead.getCount() == 0).as("observed blocked lock or original unlocked snapshot").isTrue();
                release.countDown(); left.get(15, TimeUnit.SECONDS); right.get(15, TimeUnit.SECONDS);
                lastRaceBlocked=blocked;
                if(requireCanonicalLock)assertThat(blocked).as("canonical aggregate writer waits for the row lock").isTrue();
                System.out.println("ZIP_RACE committed: blocker=" + firstPid.get() + " writer=" + secondPid.get() + " pessimisticWait=" + blocked);
            } finally { release.countDown(); detailCommitted.countDown(); }
        }
    }
    private int pid() { return jdbc.queryForObject("select pg_backend_pid()", Integer.class); }
    private static void await(CountDownLatch latch) { try { if (!latch.await(15, TimeUnit.SECONDS)) throw new AssertionError("latch timeout"); } catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new AssertionError(e); } }

    @Test void customerActivationAuditsExactlyOneCommittedTransition() { jdbc.update("update customers set active=false where id=?", customer); customerService.updateActive(customer, true); transitionAudit("CUSTOMER", customer, true); }
    @Test void customerDeactivationAuditsExactlyOneCommittedTransition() { customerService.updateActive(customer, false); transitionAudit("CUSTOMER", customer, false); }
    @Test void producerActivationAuditsExactlyOneCommittedTransition() { jdbc.update("update producers set active=false where id=?", producer); producerService.updateActive(producer, true); transitionAudit("PRODUCER", producer, true); }
    @Test void producerDeactivationAuditsExactlyOneCommittedTransition() { producerService.updateActive(producer, false); transitionAudit("PRODUCER", producer, false); }
    @Test void customerNoOpsCreateNoEvents() { customerService.updateActive(customer, true); assertThat(auditCount()).isZero(); customerService.updateActive(customer, false); customerService.updateActive(customer, false); transitionAudit("CUSTOMER", customer, false); }
    @Test void producerNoOpsCreateNoEvents() { producerService.updateActive(producer, true); assertThat(auditCount()).isZero(); producerService.updateActive(producer, false); producerService.updateActive(producer, false); transitionAudit("PRODUCER", producer, false); }
    @Test void businessAndAuditRollBackTogether() {
        transactions.executeWithoutResult(s -> { customerService.updateActive(customer, false); producerService.updateActive(producer, false); em.flush(); assertThat(auditCount()).isEqualTo(2); s.setRollbackOnly(); });
        assertThat(auditCount()).isZero(); assertThat(jdbc.queryForObject("select active from customers where id=?", Boolean.class, customer)).isTrue(); assertThat(jdbc.queryForObject("select active from producers where id=?", Boolean.class, producer)).isTrue();
    }
    @Test void mediaRollbackKeepsPreviousFileAndDeletesUncommittedReplacement() throws Exception {
        replace(0); transactions.executeWithoutResult(s -> { media.replace(product, png(1)); s.setRollbackOnly(); }); mediaIntegrity(0);
        transactions.executeWithoutResult(s -> { media.remove(product); s.setRollbackOnly(); }); mediaIntegrity(0);
    }
    @Test void crossTenantMutationsFailWithoutAuditOrFilesystemWrites() {
        var p = new AuthenticatedUserPrincipal(UUID.randomUUID(), UUID.randomUUID(), "foreign", Set.of(UserRole.ORG_ADMIN)); SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(p, null, List.of()));
        assertThatThrownBy(() -> customerService.updateActive(customer, false)).isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
        assertThatThrownBy(() -> producerService.updateActive(producer, false)).isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
        assertThatThrownBy(() -> productService.updateActive(product, false)).isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
        assertThatThrownBy(() -> transactions.executeWithoutResult(s -> media.replace(product, png(1)))).isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
        assertThat(auditCount()).isZero(); assertThat(files.resolve(org.toString())).doesNotExist();
    }
    private long auditCount() { return jdbc.queryForObject("select count(*) from audit_events where organization_id=? and action in ('ACTIVATE','DEACTIVATE')", Long.class, org); }
    private void transitionAudit(String type, UUID id, boolean active) {
        var events = jdbc.queryForList("select entity_type,entity_id,organization_id,actor_user_id,action,metadata_json::text as metadata,occurred_at from audit_events where organization_id=? and action in ('ACTIVATE','DEACTIVATE')", org);
        assertThat(events).hasSize(1); var event = events.getFirst();
        assertThat(event.get("entity_type")).isEqualTo(type); assertThat(event.get("entity_id")).isEqualTo(id); assertThat(event.get("organization_id")).isEqualTo(org); assertThat(event.get("actor_user_id")).isEqualTo(actor); assertThat(event.get("action")).isEqualTo(active ? "ACTIVATE" : "DEACTIVATE"); assertThat(event.get("occurred_at")).isNotNull();
        assertThat(event.get("metadata").toString()).contains("\"fromActive\": " + !active, "\"toActive\": " + active);
        assertThat(jdbc.queryForObject("select count(*) from audit_events e, lateral jsonb_object_keys(e.metadata_json) k where e.organization_id=? and e.action in ('ACTIVATE','DEACTIVATE')", Long.class, org)).isEqualTo(2);
    }
}
