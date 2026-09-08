package com.halerp.backend.platform.application;

import com.halerp.backend.platform.domain.PlatformUser;
import com.halerp.backend.platform.persistence.PlatformUserRepository;
import com.halerp.backend.user.application.UserService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@ConditionalOnProperty(name = "halerp.security.platform-admin.enabled", havingValue = "true")
public class PlatformAdminInitializer implements ApplicationRunner {
    private final String username;
    private final String password;
    private final String firstName;
    private final String lastName;
    private final String email;
    private final PlatformUserRepository users;
    private final PasswordEncoder passwordEncoder;

    public PlatformAdminInitializer(
            @Value("${halerp.security.platform-admin.username:}") String username,
            @Value("${halerp.security.platform-admin.password:}") String password,
            @Value("${halerp.security.platform-admin.first-name:}") String firstName,
            @Value("${halerp.security.platform-admin.last-name:}") String lastName,
            @Value("${halerp.security.platform-admin.email:}") String email,
            PlatformUserRepository users, PasswordEncoder passwordEncoder) {
        this.username = username;
        this.password = password;
        this.firstName = firstName;
        this.lastName = lastName;
        this.email = email;
        this.users = users;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (username.isBlank()) {
            throw new IllegalStateException("Platform administrator configuration is incomplete");
        }
        String normalizedUsername = UserService.normalize(username);
        // Never overwrite an existing account or require its initial-create fields again.
        if (users.existsByUsername(normalizedUsername)) return;
        if (users.count() > 0) {
            throw new IllegalStateException("Platform administrator already exists");
        }
        if (password.isBlank() || firstName.isBlank() || lastName.isBlank()) {
            throw new IllegalStateException("Platform administrator configuration is incomplete");
        }
        UserService.validatePassword(password);
        users.saveAndFlush(new PlatformUser(normalizedUsername, text(email), passwordEncoder.encode(password),
                firstName.trim(), lastName.trim()));
    }

    private static String text(String value) { return value == null || value.isBlank() ? null : value.trim(); }
}
