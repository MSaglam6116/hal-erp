package com.halerp.backend.shared.security;

import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.platform.persistence.PlatformUserRepository;
import com.halerp.backend.user.domain.*;
import com.halerp.backend.user.persistence.AppUserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.*;
import org.junit.jupiter.api.*;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.*;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JwtSecurityVersionTests {
    private JwtDecoder decoder; private AppUserRepository users; private PlatformUserRepository platformUsers; private RestAuthenticationEntryPoint entryPoint;
    private JwtAuthenticationFilter filter; private HttpServletRequest request; private HttpServletResponse response; private FilterChain chain;
    private AppUser user; private UUID userId,organizationId;
    @BeforeEach void setup(){decoder=mock(JwtDecoder.class);users=mock(AppUserRepository.class);platformUsers=mock(PlatformUserRepository.class);entryPoint=mock(RestAuthenticationEntryPoint.class);filter=new JwtAuthenticationFilter(decoder,users,platformUsers,entryPoint);request=mock(HttpServletRequest.class);response=mock(HttpServletResponse.class);chain=mock(FilterChain.class);userId=UUID.randomUUID();organizationId=UUID.randomUUID();Organization org=mock(Organization.class);when(org.getId()).thenReturn(organizationId);when(org.isActive()).thenReturn(true);user=new AppUser(org,"ADMIN",null,"hash","Admin","User",Set.of(UserRole.ORG_ADMIN));ReflectionTestUtils.setField(user,"id",userId);ReflectionTestUtils.setField(user,"active",true);when(request.getRequestURI()).thenReturn("/api/users");when(request.getMethod()).thenReturn("GET");when(request.getHeader("Authorization")).thenReturn("Bearer token");when(users.findById(userId)).thenReturn(Optional.of(user));}
    @AfterEach void clear(){SecurityContextHolder.clearContext();}
    @Test void matchingVersionAuthenticates() throws Exception {Jwt token=jwt(0L,List.of("ORG_ADMIN"));when(decoder.decode("token")).thenReturn(token);filter.doFilter(request,response,chain);verify(chain).doFilter(request,response);verifyNoInteractions(entryPoint);}
    @Test void accessOrPasswordVersionChangeRejectsOldToken() throws Exception {user.accessChanged();Jwt token=jwt(0L,List.of("ORG_ADMIN"));when(decoder.decode("token")).thenReturn(token);filter.doFilter(request,response,chain);verify(entryPoint).commence(eq(request),eq(response),any());verify(chain,never()).doFilter(any(),any());}
    @Test void databaseRoleChangeRejectsOldClaims() throws Exception {user.replaceRoles(Set.of(UserRole.SALES));Jwt token=jwt(1L,List.of("ORG_ADMIN"));when(decoder.decode("token")).thenReturn(token);filter.doFilter(request,response,chain);verify(entryPoint).commence(eq(request),eq(response),any());verify(chain,never()).doFilter(any(),any());}
    @Test void downstreamIllegalArgumentIsNotMisreportedAsInvalidToken() throws Exception {Jwt token=jwt(0L,List.of("ORG_ADMIN"));when(decoder.decode("token")).thenReturn(token);doThrow(new IllegalArgumentException("downstream")).when(chain).doFilter(request,response);assertThrows(IllegalArgumentException.class,()->filter.doFilter(request,response,chain));verifyNoInteractions(entryPoint);}
    private Jwt jwt(long version,List<String> roles){Jwt jwt=mock(Jwt.class);when(jwt.getSubject()).thenReturn(userId.toString());when(jwt.getClaimAsString("organizationId")).thenReturn(organizationId.toString());when(jwt.getClaimAsString("username")).thenReturn("ADMIN");when(jwt.getClaimAsStringList("roles")).thenReturn(roles);when(jwt.getClaim("securityVersion")).thenReturn(version);return jwt;}
}
