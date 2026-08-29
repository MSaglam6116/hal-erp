package com.halerp.backend.shared.security;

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
    private final RestAuthenticationEntryPoint authenticationEntryPoint;

    public JwtAuthenticationFilter(JwtDecoder decoder, AppUserRepository userRepository,
                                   RestAuthenticationEntryPoint authenticationEntryPoint) {
        this.decoder = decoder;
        this.userRepository = userRepository;
        this.authenticationEntryPoint = authenticationEntryPoint;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return ("POST".equals(request.getMethod()) && "/api/auth/login".equals(path))
                || "/actuator/health".equals(path) || "/actuator/info".equals(path);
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
            UUID organizationId = UUID.fromString(jwt.getClaimAsString("organizationId"));
            var user = userRepository.findById(userId).orElseThrow(() -> new BadCredentialsException("Invalid token"));
            Object securityVersionClaim = jwt.getClaim("securityVersion");
            if (!user.isActive() || !user.getOrganization().isActive()
                    || !user.getOrganization().getId().equals(organizationId)
                    || !user.getUsername().equals(jwt.getClaimAsString("username"))
                    || !(securityVersionClaim instanceof Number securityVersion)
                    || securityVersion.longValue() != user.getSecurityVersion()) {
                throw new BadCredentialsException("Invalid token");
            }
            Set<UserRole> roles = parseRoles(jwt.getClaimAsStringList("roles"));
            if (!roles.equals(user.getRoles())) throw new BadCredentialsException("Invalid token");
            AuthenticatedUserPrincipal principal = new AuthenticatedUserPrincipal(
                    userId, organizationId,
                    jwt.getClaimAsString("username"), roles);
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

    private static Set<UserRole> parseRoles(List<String> values) {
        if (values == null) throw new BadCredentialsException("Invalid token");
        Set<UserRole> roles = new HashSet<>();
        for (String value : values) roles.add(UserRole.valueOf(value));
        return Set.copyOf(roles);
    }
}
