package com.halerp.backend.support;

import com.halerp.backend.support.application.ApplicationInfoContributor;
import org.junit.jupiter.api.Test;
import org.springframework.boot.actuate.info.Info;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.io.ClassPathResource;

import static org.assertj.core.api.Assertions.assertThat;

class ProductionConfigurationSafetyTests {
    @Test
    void productionProfileRequiresSecretsAndDisablesDestructiveSchemaBehavior() throws Exception {
        var properties = new YamlPropertySourceLoader()
                .load("production", new ClassPathResource("application-prod.yaml")).getFirst();

        assertThat(properties.getProperty("spring.datasource.url")).isEqualTo("${DATABASE_URL}");
        assertThat(properties.getProperty("spring.datasource.username")).isEqualTo("${DATABASE_USERNAME}");
        assertThat(properties.getProperty("spring.datasource.password")).isEqualTo("${DATABASE_PASSWORD}");
        assertThat(properties.getProperty("halerp.security.jwt.secret")).isEqualTo("${JWT_SECRET}");
        assertThat(properties.getProperty("halerp.web.cors.allowed-origins"))
                .isEqualTo("${HALERP_CORS_ALLOWED_ORIGINS}");
        assertThat(properties.getProperty("spring.jpa.hibernate.ddl-auto")).isEqualTo("validate");
        assertThat(properties.getProperty("spring.flyway.clean-disabled")).isEqualTo(true);
        assertThat(properties.getProperty("spring.flyway.baseline-on-migrate")).isEqualTo(false);
        assertThat(properties.getProperty("spring.datasource.hikari.schema")).isEqualTo("${DATABASE_SCHEMA:public}");
        assertThat(properties.getProperty("spring.flyway.default-schema")).isEqualTo("${DATABASE_SCHEMA:public}");
    }

    @Test
    void readinessIncludesDatabaseButLivenessDoesNot() throws Exception {
        var properties = new YamlPropertySourceLoader()
                .load("base", new ClassPathResource("application.yaml")).getFirst();

        assertThat(properties.getProperty("spring.datasource.hikari.schema"))
                .isEqualTo("${DATABASE_SCHEMA:public}");
        assertThat(properties.getProperty("spring.flyway.default-schema"))
                .isEqualTo("${DATABASE_SCHEMA:public}");
        assertThat(properties.getProperty("management.endpoint.health.group.readiness.include"))
                .isEqualTo("readinessState,db");
        assertThat(properties.getProperty("management.endpoint.health.group.liveness.include"))
                .isEqualTo("livenessState");
        assertThat(properties.getProperty("management.endpoint.health.show-details")).isEqualTo("never");
    }

    @Test
    void applicationInfoExposesOnlyNameAndVersion() {
        Info.Builder builder = new Info.Builder();
        new ApplicationInfoContributor("0.1.0").contribute(builder);

        assertThat(builder.build().getDetails()).containsOnlyKeys("application");
        assertThat(builder.build().getDetails().get("application").toString())
                .contains("HAL ERP Backend", "0.1.0")
                .doesNotContain("password", "secret", "token");
    }
}
