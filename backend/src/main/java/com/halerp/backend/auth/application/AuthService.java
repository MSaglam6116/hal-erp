package com.halerp.backend.auth.application;

import com.halerp.backend.auth.api.dto.*;
import com.halerp.backend.organization.domain.*;
import com.halerp.backend.organization.persistence.*;
import com.halerp.backend.platform.domain.PlatformUser;
import com.halerp.backend.platform.persistence.PlatformUserRepository;
import com.halerp.backend.shared.security.*;
import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.*;
import com.halerp.backend.user.api.dto.*;
import com.halerp.backend.user.application.*;
import com.halerp.backend.user.domain.*;
import com.halerp.backend.user.persistence.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class AuthService {
    private final OrganizationRepository organizationRepository;
    private final BranchRepository branchRepository;
    private final AppUserRepository userRepository;
    private final PlatformUserRepository platformUserRepository;
    private final UserBranchAccessRepository branchAccessRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenService tokenService;
    private final CurrentUser currentUser;
    private final AuditService auditService;
    private final String dummyPasswordHash;

    public AuthService(OrganizationRepository organizationRepository, BranchRepository branchRepository,
                       AppUserRepository userRepository, PlatformUserRepository platformUserRepository,
                       UserBranchAccessRepository branchAccessRepository, PasswordEncoder passwordEncoder,
                       JwtTokenService tokenService, CurrentUser currentUser, AuditService auditService) {
        this.organizationRepository = organizationRepository;
        this.branchRepository = branchRepository;
        this.userRepository = userRepository;
        this.platformUserRepository = platformUserRepository;
        this.branchAccessRepository = branchAccessRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
        this.currentUser = currentUser;
        this.auditService = auditService;
        this.dummyPasswordHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        // Choose one realm; authentication failure never falls back to another realm.
        if (request.organizationCode() == null || request.organizationCode().isBlank()) {
            return platformLogin(new PlatformLoginRequest(request.username(), request.password()));
        }
        String organizationCode = normalize(request.organizationCode());
        String username = UserService.normalize(request.username());
        Organization organization = organizationRepository.findByCode(organizationCode).orElse(null);
        AppUser user = organization == null ? null
                : userRepository.findByOrganizationIdAndUsername(organization.getId(), username).orElse(null);
        String candidateHash = user == null ? dummyPasswordHash : user.getPasswordHash();
        boolean passwordMatches = passwordEncoder.matches(request.password(), candidateHash);
        if (organization == null || !organization.isActive() || user == null || !user.isActive() || !passwordMatches) {
            throw new InvalidCredentialsException();
        }
        JwtTokenService.IssuedToken token = tokenService.issue(user);
        return new LoginResponse(token.value(), "Bearer", token.expiresAt(), AccountType.ORGANIZATION);
    }

    @Transactional(readOnly = true)
    public LoginResponse platformLogin(PlatformLoginRequest request) {
        String username = UserService.normalize(request.username());
        PlatformUser user = platformUserRepository.findByUsername(username).orElse(null);
        String candidateHash = user == null ? dummyPasswordHash : user.getPasswordHash();
        boolean passwordMatches = passwordEncoder.matches(request.password(), candidateHash);
        if (user == null || !user.isActive() || user.getRole() != UserRole.SUPER_ADMIN || !passwordMatches) {
            throw new InvalidCredentialsException();
        }
        JwtTokenService.IssuedToken token = tokenService.issue(user);
        return new LoginResponse(token.value(), "Bearer", token.expiresAt(), AccountType.PLATFORM);
    }

    @Transactional
    public void changePassword(ChangePasswordRequest request) {
        if (currentUser.isPlatformAdmin()) {
            PlatformUser user = platformUserRepository.findById(currentUser.userId())
                    .orElseThrow(InvalidCredentialsException::new);
            if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
                throw new InvalidCredentialsException();
            }
            UserService.validatePassword(request.newPassword());
            user.changePassword(passwordEncoder.encode(request.newPassword()));
            platformUserRepository.saveAndFlush(user);
            return;
        }
        AppUser user = userRepository.findById(currentUser.userId())
                .orElseThrow(InvalidCredentialsException::new);
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new InvalidCredentialsException();
        }
        UserService.validatePassword(request.newPassword());
        user.changePassword(passwordEncoder.encode(request.newPassword()));
        userRepository.saveAndFlush(user);
        auditService.record(user.getOrganization().getId(), null, AuditEntityType.USER, user.getId(),
                AuditAction.PASSWORD_CHANGE, Map.of("username", user.getUsername()));
    }

    @Transactional(readOnly = true)
    public SessionUserResponse me() {
        if (currentUser.isPlatformAdmin()) {
            PlatformUser user = platformUserRepository.findById(currentUser.userId())
                    .orElseThrow(InvalidCredentialsException::new);
            return new SessionUserResponse(AccountType.PLATFORM, user.getId(), null, user.getUsername(),
                    user.getEmail(), user.getFirstName(), user.getLastName(), user.isActive(),
                    Set.of(UserRole.SUPER_ADMIN), List.of(), user.getCreatedAt(), user.getUpdatedAt());
        }
        AppUser user = userRepository.findById(currentUser.userId())
                .orElseThrow(InvalidCredentialsException::new);
        List<Branch> branches = user.getRoles().contains(UserRole.ORG_ADMIN)
                ? branchRepository.findAllByCompanyOrganizationIdAndActiveTrueOrderByNameAsc(
                        currentUser.organizationId()).stream().filter(branch -> branch.getCompany().isActive()).toList()
                : branchAccessRepository.findAllByUserIdOrderByBranchNameAsc(user.getId()).stream()
                    .map(UserBranchAccess::getBranch)
                    .filter(branch -> branch.isActive() && branch.getCompany().isActive()).toList();
        List<UserBranchResponse> branchResponses = branches.stream()
                .map(branch -> new UserBranchResponse(branch.getId(), branch.getCode(), branch.getName())).toList();
        return new SessionUserResponse(AccountType.ORGANIZATION, user.getId(), user.getOrganization().getId(),
                user.getUsername(), user.getEmail(), user.getFirstName(), user.getLastName(), user.isActive(),
                Set.copyOf(user.getRoles()), branchResponses, user.getCreatedAt(), user.getUpdatedAt());
    }

    private static String normalize(String value) { return value.trim().toUpperCase(Locale.ROOT); }
}
