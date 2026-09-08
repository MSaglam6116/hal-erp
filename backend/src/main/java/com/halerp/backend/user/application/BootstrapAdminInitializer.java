package com.halerp.backend.user.application;

import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.organization.persistence.OrganizationRepository;
import com.halerp.backend.user.domain.*;
import com.halerp.backend.user.persistence.AppUserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Component
@ConditionalOnProperty(name = "halerp.security.bootstrap.enabled", havingValue = "true")
public class BootstrapAdminInitializer implements ApplicationRunner {
    private final String organizationCode;
    private final String username;
    private final String password;
    private final OrganizationRepository organizationRepository;
    private final AppUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public BootstrapAdminInitializer(
            @Value("${halerp.security.bootstrap.organization-code:}") String organizationCode,
            @Value("${halerp.security.bootstrap.admin-username:}") String username,
            @Value("${halerp.security.bootstrap.admin-password:}") String password,
            OrganizationRepository organizationRepository, AppUserRepository userRepository,
            PasswordEncoder passwordEncoder) {
        this.organizationCode = organizationCode;
        this.username = username;
        this.password = password;
        this.organizationRepository = organizationRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        boolean anyConfigured = !organizationCode.isBlank() || !username.isBlank() || !password.isBlank();
        boolean allConfigured = !organizationCode.isBlank() && !username.isBlank() && !password.isBlank();
        if (!anyConfigured) return;
        if (!allConfigured) throw new IllegalStateException("Bootstrap administrator configuration is incomplete");

        Organization organization = organizationRepository.findByCodeForUpdate(normalize(organizationCode))
                .orElseThrow(() -> new IllegalStateException("Bootstrap organization was not found"));
        if (!organization.isActive()) throw new IllegalStateException("Bootstrap organization is inactive");
        if (userRepository.existsByOrganizationId(organization.getId())) return;

        UserService.validatePassword(password);
        AppUser admin = new AppUser(organization, UserService.normalize(username), null,
                passwordEncoder.encode(password), "Bootstrap", "Administrator", Set.of(UserRole.ORG_ADMIN));
        userRepository.saveAndFlush(admin);
    }

    private static String normalize(String value) { return value.trim().toUpperCase(Locale.ROOT); }
}
