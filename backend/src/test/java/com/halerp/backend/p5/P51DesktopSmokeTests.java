package com.halerp.backend.p5;

import com.halerp.backend.platform.domain.PlatformUser;
import com.halerp.backend.platform.persistence.PlatformUserRepository;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.vendor.HibernateJpaDialect;
import org.springframework.transaction.TransactionDefinition;
import jakarta.persistence.EntityManager;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.net.ServerSocket;
import java.net.InetAddress;
import java.sql.*;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import static org.assertj.core.api.Assertions.*;

/** Explicitly enabled: opens only an invisible Electron window and uses a disposable DB schema. */
@EnabledIfSystemProperty(named = "halerp.p51.ui-smoke", matches = "true")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(P51DesktopSmokeTests.DisposableSchemaTransactions.class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class P51DesktopSmokeTests {
    private static final String SCHEMA = "p51_smoke_" + UUID.randomUUID().toString().replace("-", "");
    private static final String SECRET = UUID.randomUUID().toString() + UUID.randomUUID();
    @DynamicPropertySource static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.hikari.schema", () -> SCHEMA);
        registry.add("spring.flyway.default-schema", () -> SCHEMA);
        registry.add("spring.jpa.properties.hibernate.default_schema", () -> SCHEMA);
        registry.add("halerp.security.jwt.secret", () -> SECRET);
        registry.add("halerp.security.jwt.expiration-minutes", () -> 60);
        registry.add("halerp.security.bootstrap.enabled", () -> false);
        registry.add("halerp.security.platform-admin.enabled", () -> false);
        registry.add("halerp.provisioning.enabled", () -> false);
        registry.add("halerp.web.cors.allowed-origins", () -> "halerp://app");
    }
    @Autowired PlatformUserRepository users;
    @Autowired PasswordEncoder encoder;
    @Autowired DataSource dataSource;
    @LocalServerPort int port;

    @TestConfiguration(proxyBeanMethods = false)
    static class DisposableSchemaTransactions {
        @Bean static BeanPostProcessor smokeTransactionSchema() {
            return new BeanPostProcessor() {
                @Override public Object postProcessBeforeInitialization(Object bean, String name) {
                    if (bean instanceof JpaTransactionManager manager) {
                        manager.setJpaDialect(new HibernateJpaDialect() {
                            @Override public Object beginTransaction(EntityManager entityManager, TransactionDefinition definition) throws SQLException {
                                Object state = super.beginTransaction(entityManager, definition);
                                // Transaction pooling can discard session search_path. SET LOCAL
                                // keeps native SQL and trigger lookups inside this disposable schema.
                                entityManager.unwrap(org.hibernate.Session.class).doWork(connection -> {
                                    try (Statement statement = connection.createStatement()) {
                                        statement.execute("SET LOCAL search_path TO " + SCHEMA);
                                    }
                                });
                                return state;
                            }
                        });
                    }
                    return bean;
                }
            };
        }
    }

    @Test void realBackendAndBuiltDesktopAt1366By768() throws Exception {
        String username = "P51.SMOKE.ADMIN";
        String password = "P51-" + UUID.randomUUID();
        users.saveAndFlush(new PlatformUser(username, null, encoder.encode(password), "Platform", "Yöneticisi"));
        Path desktop = Path.of("..", "desktop").toAbsolutePath().normalize();
        try (ServerSocket transfer = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))) {
        transfer.setSoTimeout(30000);
        Process child = new ProcessBuilder(desktop.resolve("node_modules/electron/dist/electron.exe").toString(),
                desktop.resolve("tests/p51-ui-smoke.cjs").toString(), "--smoke-port=" + transfer.getLocalPort())
                .directory(desktop.toFile()).redirectError(ProcessBuilder.Redirect.INHERIT).start();
        try {
            // Windows GUI processes do not reliably inherit stdin. Use a one-use
            // loopback socket; disposable credentials never enter argv or files.
            String input = "{\"apiUrl\":\"http://localhost:" + port + "\",\"username\":\"" + username + "\",\"password\":\"" + password + "\"}";
            try (var channel = transfer.accept()) { channel.getOutputStream().write(input.getBytes(StandardCharsets.UTF_8)); }
            var output = new StringBuilder();
            Thread reader = Thread.ofVirtual().start(() -> {
                try (var lines = child.inputReader(StandardCharsets.UTF_8)) { String line; while ((line = lines.readLine()) != null) { output.append(line).append('\n'); System.out.println(line); } }
                catch (Exception e) { throw new RuntimeException("Smoke output could not be read", e); }
            });
            assertThat(child.waitFor(Duration.ofMinutes(8).toMillis(), TimeUnit.MILLISECONDS)).as("Desktop smoke finished").isTrue();
            reader.join(5000);
            assertThat(child.exitValue()).as(output.toString()).isZero();
            assertThat(output.toString()).contains("P51_UI_SMOKE_PASS");
        } finally { if (child.isAlive()) child.destroyForcibly(); }
        }
    }
    @AfterAll void removeOnlyDisposableSchema() throws Exception {
        if (!SCHEMA.matches("p51_smoke_[a-f0-9]{32}")) throw new IllegalStateException("Unsafe smoke schema");
        try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            connection.setSchema("public"); statement.execute("DROP SCHEMA IF EXISTS " + SCHEMA + " CASCADE");
        }
        System.out.println("P51 disposable smoke schema removed; no demo business records retained.");
    }
}
