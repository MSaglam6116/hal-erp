package com.halerp.backend.support;

import org.junit.jupiter.api.Test;
import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.support.SpringFactoriesLoader;
import org.springframework.core.io.ClassPathResource;

import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TestDatabaseSafetyTests {
    private static final String EXTERNAL_URL = "jdbc:postgresql://192.0.2.1/persistent_database";
    private static final TestDatabaseSafetyEnvironmentPostProcessor.DatabaseSettings ISOLATED =
            new TestDatabaseSafetyEnvironmentPostProcessor.DatabaseSettings(
                    "jdbc:postgresql://127.0.0.1:65432/halerp_test",
                    "halerp_test",
                    "halerp_test",
                    "test-instance");

    @Test
    void missingTestProfileFailsBeforeDatabaseInfrastructureStarts() {
        StandardEnvironment environment = environmentWithExternalOverrides();
        environment.setActiveProfiles("not-test");
        AtomicBoolean requested = new AtomicBoolean();
        var processor = new TestDatabaseSafetyEnvironmentPostProcessor(() -> {
            requested.set(true);
            return ISOLATED;
        });

        assertThatThrownBy(() -> processor.postProcessEnvironment(environment, new SpringApplication()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("without the explicit 'test' profile")
                .hasMessageContaining("no database was contacted");
        assertThat(requested).isFalse();
    }

    @Test
    void isolatedContainerSettingsOverrideExternalDatasourceAndFlywayProperties() {
        StandardEnvironment environment = environmentWithExternalOverrides();
        environment.setActiveProfiles("test");
        environment.getPropertySources().addFirst(new MapPropertySource("test-profile", Map.of(
                TestDatabaseSafetyEnvironmentPostProcessor.REQUIRED_MARKER_PROPERTY, true)));

        new TestDatabaseSafetyEnvironmentPostProcessor(() -> ISOLATED)
                .postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty("spring.datasource.url")).isEqualTo(ISOLATED.jdbcUrl());
        assertThat(environment.getProperty("spring.flyway.url")).isEqualTo(ISOLATED.jdbcUrl());
        assertThat(environment.getProperty(TestDatabaseSafetyEnvironmentPostProcessor.ISOLATED_MARKER_PROPERTY))
                .isEqualTo("true");
        assertThat(environment.getPropertySources().iterator().next().getName())
                .isEqualTo(TestDatabaseSafetyEnvironmentPostProcessor.PROPERTY_SOURCE_NAME);
    }

    @Test
    void testProfileIsFailClosedAndKeepsFlywayOnForTheDisposableDatabase() throws Exception {
        var properties = new YamlPropertySourceLoader()
                .load("test", new ClassPathResource("application-test.yaml")).getFirst();

        assertThat(properties.getProperty("spring.config.activate.on-profile")).isEqualTo("test");
        assertThat(properties.getProperty("spring.datasource.url"))
                .isEqualTo("jdbc:halerp-test-isolation:required");
        assertThat(properties.getProperty("spring.flyway.url"))
                .isEqualTo("jdbc:halerp-test-isolation:required");
        assertThat(properties.getProperty("spring.flyway.enabled")).isEqualTo(true);
        assertThat(properties.getProperty("spring.flyway.clean-disabled")).isEqualTo(true);
        assertThat(properties.getProperty(TestDatabaseSafetyEnvironmentPostProcessor.REQUIRED_MARKER_PROPERTY))
                .isEqualTo(true);
    }

    @Test
    void environmentProcessorIsRegisteredOnlyFromTestResources() throws Exception {
        var resource = new ClassPathResource("META-INF/spring.factories");
        assertThat(resource.exists()).isTrue();
        assertThat(resource.getContentAsString(java.nio.charset.StandardCharsets.UTF_8))
                .contains("org.springframework.boot.EnvironmentPostProcessor")
                .contains(TestDatabaseSafetyEnvironmentPostProcessor.class.getName());
        assertThat(SpringFactoriesLoader.loadFactoryNames(
                EnvironmentPostProcessor.class, TestDatabaseSafetyTests.class.getClassLoader()))
                .contains(TestDatabaseSafetyEnvironmentPostProcessor.class.getName());
    }

    @Test
    void nonPostgresIsolationProviderIsRejected() {
        StandardEnvironment environment = new StandardEnvironment();
        environment.setActiveProfiles("test");
        environment.getPropertySources().addFirst(new MapPropertySource("test-profile", Map.of(
                TestDatabaseSafetyEnvironmentPostProcessor.REQUIRED_MARKER_PROPERTY, true)));
        var unsafe = new TestDatabaseSafetyEnvironmentPostProcessor.DatabaseSettings(
                EXTERNAL_URL.replace("jdbc:postgresql", "jdbc:other"), "test", "test", "instance");

        assertThatThrownBy(() -> new TestDatabaseSafetyEnvironmentPostProcessor(() -> unsafe)
                .postProcessEnvironment(environment, new SpringApplication()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("did not supply a PostgreSQL JDBC URL");
    }

    private static StandardEnvironment environmentWithExternalOverrides() {
        StandardEnvironment environment = new StandardEnvironment();
        environment.getPropertySources().addFirst(new MapPropertySource("external", Map.of(
                "spring.datasource.url", EXTERNAL_URL,
                "spring.datasource.username", "external_user",
                "spring.datasource.password", "external_password",
                "spring.flyway.url", EXTERNAL_URL,
                "spring.flyway.user", "external_user",
                "spring.flyway.password", "external_password")));
        return environment;
    }
}
