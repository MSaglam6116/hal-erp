package com.halerp.backend.support;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class TestDatabaseIsolationSpringBootTests {
    @Autowired Environment environment;
    @Autowired JdbcTemplate jdbc;
    @Autowired Flyway flyway;

    @Test
    void springAndFlywayUseOnlyTheDisposableTestcontainer() {
        assertThat(Arrays.asList(environment.getActiveProfiles())).contains("test");
        assertThat(environment.getProperty(TestDatabaseSafetyEnvironmentPostProcessor.ISOLATED_MARKER_PROPERTY,
                Boolean.class)).isTrue();
        assertThat(environment.getProperty(TestDatabaseSafetyEnvironmentPostProcessor.INSTANCE_PROPERTY))
                .isNotBlank();
        assertThat(jdbc.queryForObject("select current_database()", String.class)).isEqualTo("halerp_test");
        assertThat(flyway.getConfiguration().getDataSource()).isNotNull();
        assertThat(flyway.info().current()).isNotNull();
    }
}
