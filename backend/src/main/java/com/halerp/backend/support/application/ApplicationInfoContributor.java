package com.halerp.backend.support.application;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.actuate.info.Info;
import org.springframework.boot.actuate.info.InfoContributor;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class ApplicationInfoContributor implements InfoContributor {
    private final String version;

    public ApplicationInfoContributor(@Value("${halerp.application.version:development}") String version) {
        this.version = version;
    }

    @Override
    public void contribute(Info.Builder builder) {
        builder.withDetail("application", Map.of("name", "HAL ERP Backend", "version", version));
    }
}
