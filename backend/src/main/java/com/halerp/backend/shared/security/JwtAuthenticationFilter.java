package com.halerp.backend.shared.security;

import com.halerp.backend.platform.persistence.PlatformUserRepository;
import com.halerp.backend.user.domain.UserRole;
import com.halerp.backend.user.persistence.AppUserRepository;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.springframework.security.authentication.*;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.*;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {
    private final JwtDecoder decoder;
    private final AppUserRepository userRepository;
    private final PlatformUserRepository platformUserRepository;
    private final RestAuthenticationEntryPoint authenticationEntryPoint;

    public JwtAuthenticationFilter(JwtDecoder decoder, AppUserRepository userRepository,
                                   PlatformUserRepository platformUserRepository,
                                   RestAuthenticationEntryPoint authenticationEntryPoint) {
        this.decoder = decoder;
        this.userRepository = userRepository;
        this.platformUserRepository = platformUserRepository;
        this.authenticationEntryPoint = authenticationEntryPoint;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = applicationPath(request);
        return ("POST".equals(request.getMethod())
                && ("/api/auth/login".equals(path) || "/api/platform/auth/login".equals(path)))
                || path.startsWith("/actuator/health") || "/actuator/info".equals(path);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String authorization = request.getHeader("Authorization");
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }
        String token = authorization.substring(7).trim();
        if (token.isEmpty()) {
            authenticationEntryPoint.commence(request, response, new BadCredentialsException("Invalid token"));
            return;
        }
        try {
            Jwt jwt = decoder.decode(token);
            UUID userId = UUID.fromString(jwt.getSubject());
            String username = jwt.getClaimAsString("username");
            Object securityVersionClaim = jwt.getClaim("securityVersion");
            if (!(securityVersionClaim instanceof Number securityVersion)) {
                throw new BadCredentialsException("Invalid token");
            }
            String accountTypeClaim = jwt.getClaimAsString("accountType");
            AccountType accountType = accountTypeClaim == null
                    ? AccountType.ORGANIZATION : AccountType.valueOf(accountTypeClaim);
            Set<UserRole> roles = parseRoles(jwt.getClaimAsStringList("roles"));
            AuthenticatedUserPrincipal principal;
            if (accountType == AccountType.PLATFORM) {
                if (jwt.getClaimAsString("organizationId") != null || !roles.equals(Set.of(UserRole.SUPER_ADMIN))) {
                    throw new BadCredentialsException("Invalid token");
                }
                var user = platformUserRepository.findById(userId)
                        .orElseThrow(() -> new BadCredentialsException("Invalid token"));
                if (!user.isActive() || user.getRole() != UserRole.SUPER_ADMIN
                        || !user.getUsername().equals(username)
                        || securityVersion.longValue() != user.getSecurityVersion()) {
                    throw new BadCredentialsException("Invalid token");
                }
                principal = AuthenticatedUserPrincipal.platform(userId, username);
            } else {
                UUID organizationId = UUID.fromString(jwt.getClaimAsString("organizationId"));
                var user = userRepository.findById(userId)
                        .orElseThrow(() -> new BadCredentialsException("Invalid token"));
                if (!user.isActive() || !user.getOrganization().isActive()
                        || !user.getOrganization().getId().equals(organizationId)
                        || !user.getUsername().equals(username)
                        || securityVersion.longValue() != user.getSecurityVersion()
                        || roles.contains(UserRole.SUPER_ADMIN) || !roles.equals(user.getRoles())) {
                    throw new BadCredentialsException("Invalid token");
                }
                principal = new AuthenticatedUserPrincipal(userId, organizationId, username, roles);
            }
            List<SimpleGrantedAuthority> authorities = roles.stream()
                    .map(role -> new SimpleGrantedAuthority("ROLE_" + role.name())).toList();
            SecurityContextHolder.getContext().setAuthentication(
                    new UsernamePasswordAuthenticationToken(principal, null, authorities));
        } catch (JwtException | IllegalArgumentException | AuthenticationException exception) {
            SecurityContextHolder.clearContext();
            authenticationEntryPoint.commence(request, response, new BadCredentialsException("Invalid token"));
            return;
        }
        filterChain.doFilter(request, response);
    }

    private static String applicationPath(HttpServletRequest request) {
        String path = request.getRequestURI();
        String contextPath = request.getContextPath();
        return contextPath != null && !contextPath.isEmpty() && path.startsWith(contextPath)
                ? path.substring(contextPath.length()) : path;
    }

    private static Set<UserRole> parseRoles(List<String> values) {
        if (values == null) throw new BadCredentialsException("Invalid token");
        Set<UserRole> roles = new HashSet<>();
        for (String value : values) roles.add(UserRole.valueOf(value));
        return Set.copyOf(roles);
    }
}
