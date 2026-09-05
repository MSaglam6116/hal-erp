package com.halerp.backend.shared.security;

import com.halerp.backend.platform.domain.PlatformUser;
import com.halerp.backend.user.domain.AppUser;
import com.halerp.backend.user.domain.UserRole;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;

import java.time.*;
import java.util.Set;
import java.util.UUID;

@Service
public class JwtTokenService {
    private final JwtEncoder encoder;
    private final JwtProperties properties;

    public JwtTokenService(JwtEncoder encoder, JwtProperties properties) {
        this.encoder = encoder;
        this.properties = properties;
    }

    public IssuedToken issue(AppUser user) {
        return issue(user.getId(), user.getOrganization().getId(), user.getUsername(), user.getSecurityVersion(),
                user.getRoles(), AccountType.ORGANIZATION);
    }

    public IssuedToken issue(PlatformUser user) {
        return issue(user.getId(), null, user.getUsername(), user.getSecurityVersion(),
                Set.of(UserRole.SUPER_ADMIN), AccountType.PLATFORM);
    }

    private IssuedToken issue(UUID userId, UUID organizationId, String username, long securityVersion,
                              Set<UserRole> roles, AccountType accountType) {
        Instant issuedAt = Instant.now();
        Instant expiresAt = issuedAt.plus(Duration.ofMinutes(properties.expirationMinutes()));
        JwtClaimsSet.Builder builder = JwtClaimsSet.builder()
                .issuedAt(issuedAt).expiresAt(expiresAt).subject(userId.toString())
                .claim("accountType", accountType.name())
                .claim("username", username)
                .claim("securityVersion", securityVersion)
                .claim("roles", roles.stream().map(Enum::name).sorted().toList());
        if (organizationId != null) builder.claim("organizationId", organizationId.toString());
        JwtClaimsSet claims = builder.build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).type("JWT").build();
        return new IssuedToken(encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue(), expiresAt);
    }

    public record IssuedToken(String value, Instant expiresAt) {}
}
