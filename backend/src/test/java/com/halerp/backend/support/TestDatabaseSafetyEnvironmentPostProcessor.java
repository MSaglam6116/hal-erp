package com.halerp.backend.support;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Test-classpath-only database boundary. It runs while Spring prepares the environment,
 * before Flyway or the application DataSource can be created.
 */
public final class TestDatabaseSafetyEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {
    static final String PROPERTY_SOURCE_NAME = "halerpIsolatedTestDatabase";
    static final String TEST_PROFILE = "test";
    static final String REQUIRED_MARKER_PROPERTY = "halerp.test-database.isolation-required";
    static final String ISOLATED_MARKER_PROPERTY = "halerp.test-database.isolated";
    static final String INSTANCE_PROPERTY = "halerp.test-database.instance-id";

    private final Supplier<DatabaseSettings> databaseSettings;

    public TestDatabaseSafetyEnvironmentPostProcessor() {
        this(IsolatedPostgres::settings);
    }

    TestDatabaseSafetyEnvironmentPostProcessor(Supplier<DatabaseSettings> databaseSettings) {
        this.databaseSettings = Objects.requireNonNull(databaseSettings, "databaseSettings");
    }

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        requireTestProfile(environment);
        if (!environment.getProperty(REQUIRED_MARKER_PROPERTY, Boolean.class, false)) {
            throw new IllegalStateException("HAL ERP test database isolation is not enabled");
        }

        DatabaseSettings settings = Objects.requireNonNull(databaseSettings.get(), "databaseSettings");
        validateContainerSettings(settings);

        Map<String, Object> isolated = new LinkedHashMap<>();
        isolated.put("spring.datasource.url", settings.jdbcUrl());
        isolated.put("spring.datasource.username", settings.username());
        isolated.put("spring.datasource.password", settings.password());
        isolated.put("spring.datasource.driver-class-name", "org.postgresql.Driver");
        isolated.put("spring.flyway.url", settings.jdbcUrl());
        isolated.put("spring.flyway.user", settings.username());
        isolated.put("spring.flyway.password", settings.password());
        isolated.put(ISOLATED_MARKER_PROPERTY, true);
        isolated.put(INSTANCE_PROPERTY, settings.instanceId());
        environment.getPropertySources().addFirst(new MapPropertySource(PROPERTY_SOURCE_NAME, isolated));

        verifyInstalledSettings(environment, settings);
    }

    private static void requireTestProfile(ConfigurableEnvironment environment) {
        if (Arrays.stream(environment.getActiveProfiles()).noneMatch(TEST_PROFILE::equals)) {
            throw new IllegalStateException(
                    "Refusing Spring test startup without the explicit 'test' profile; no database was contacted");
        }
    }

    private static void validateContainerSettings(DatabaseSettings settings) {
        if (!settings.jdbcUrl().startsWith("jdbc:postgresql://")) {
            throw new IllegalStateException("Isolated test provider did not supply a PostgreSQL JDBC URL");
        }
        if (settings.instanceId().isBlank()) {
            throw new IllegalStateException("Isolated test provider did not supply an instance identity");
        }
    }

    private static void verifyInstalledSettings(ConfigurableEnvironment environment, DatabaseSettings settings) {
        if (!settings.jdbcUrl().equals(environment.getRequiredProperty("spring.datasource.url"))
                || !settings.jdbcUrl().equals(environment.getRequiredProperty("spring.flyway.url"))
                || !settings.instanceId().equals(environment.getRequiredProperty(INSTANCE_PROPERTY))) {
            throw new IllegalStateException("External configuration overrode the isolated test database boundary");
        }
    }

    @Override
    public int getOrder() {
        // Configuration data and the test profile must be available before this boundary is installed.
        return Ordered.LOWEST_PRECEDENCE;
    }

    record DatabaseSettings(String jdbcUrl, String username, String password, String instanceId) {
        DatabaseSettings {
            Objects.requireNonNull(jdbcUrl, "jdbcUrl");
            Objects.requireNonNull(username, "username");
            Objects.requireNonNull(password, "password");
            Objects.requireNonNull(instanceId, "instanceId");
        }
    }

    private static final class IsolatedPostgres {
        private static final String INSTANCE_ID = UUID.randomUUID().toString();
        private static final PostgreSQLContainer<?> CONTAINER = new PostgreSQLContainer<>("postgres:17-alpine")
                .withDatabaseName("halerp_test")
                .withUsername("halerp_test")
                .withPassword("halerp_test");

        private IsolatedPostgres() {
        }

        private static synchronized DatabaseSettings settings() {
            if (!CONTAINER.isRunning()) {
                CONTAINER.start();
            }
            return new DatabaseSettings(
                    CONTAINER.getJdbcUrl(),
                    CONTAINER.getUsername(),
                    CONTAINER.getPassword(),
                    INSTANCE_ID);
        }
    }
}
