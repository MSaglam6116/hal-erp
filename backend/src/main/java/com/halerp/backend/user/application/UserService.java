package com.halerp.backend.user.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.AuditAction;
import com.halerp.backend.audit.domain.AuditEntityType;
import com.halerp.backend.organization.domain.Branch;
import com.halerp.backend.organization.persistence.BranchRepository;
import com.halerp.backend.shared.security.CurrentUser;
import com.halerp.backend.user.api.dto.*;
import com.halerp.backend.user.domain.*;
import com.halerp.backend.user.persistence.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class UserService {
    private final AppUserRepository userRepository;
    private final UserBranchAccessRepository branchAccessRepository;
    private final BranchRepository branchRepository;
    private final PasswordEncoder passwordEncoder;
    private final CurrentUser currentUser;
    private final AuditService auditService;

    public UserService(AppUserRepository userRepository, UserBranchAccessRepository branchAccessRepository,
                       BranchRepository branchRepository, PasswordEncoder passwordEncoder, CurrentUser currentUser,
                       AuditService auditService) {
        this.userRepository = userRepository;
        this.branchAccessRepository = branchAccessRepository;
        this.branchRepository = branchRepository;
        this.passwordEncoder = passwordEncoder;
        this.currentUser = currentUser;
        this.auditService = auditService;
    }

    @Transactional
    public UserResponse create(CreateUserRequest request) {
        UUID organizationId = currentUser.organizationId();
        String username = normalize(request.username());
        validatePassword(request.password());
        if (userRepository.existsByOrganizationIdAndUsername(organizationId, username)) {
            throw new DuplicateUsernameException(username);
        }
        Map<UUID, Branch> branches = loadBranches(request.branchIds(), organizationId);
        AppUser user = new AppUser(currentUser.organization(), username, trimToNull(request.email()),
                passwordEncoder.encode(request.password()), request.firstName().trim(), request.lastName().trim(),
                request.roles());
        try {
            userRepository.saveAndFlush(user);
            branchAccessRepository.saveAll(request.branchIds().stream()
                    .map(branchId -> new UserBranchAccess(user, branches.get(branchId))).toList());
            branchAccessRepository.flush();
        } catch (DataIntegrityViolationException exception) {
            throw new DuplicateUsernameException(username);
        }
        auditService.record(organizationId, null, AuditEntityType.USER, user.getId(), AuditAction.CREATE,
                Map.of("username", user.getUsername()));
        return toResponse(user, visibleBranches(user, branches.values()));
    }

    @Transactional(readOnly = true)
    public List<UserResponse> findAll() {
        List<AppUser> users = userRepository.findAllByOrganizationIdOrderByUsernameAsc(currentUser.organizationId());
        Map<UUID, List<Branch>> branches = branchesByUser(users);
        List<Branch> allActiveBranches = branchRepository
                .findAllByCompanyOrganizationIdAndActiveTrueOrderByNameAsc(currentUser.organizationId()).stream()
                .filter(branch -> branch.getCompany().isActive()).toList();
        return users.stream().map(user -> toResponse(user, user.getRoles().contains(UserRole.ORG_ADMIN)
                ? allActiveBranches : branches.getOrDefault(user.getId(), List.of()))).toList();
    }

    @Transactional(readOnly = true)
    public UserResponse findById(UUID id) {
        AppUser user = requireOwnOrganization(id);
        List<Branch> branches = branchAccessRepository.findAllByUserIdOrderByBranchNameAsc(id).stream()
                .map(UserBranchAccess::getBranch).toList();
        return toResponse(user, visibleBranches(user, branches));
    }

    @Transactional
    public UserResponse updateActive(UUID id, boolean active) {
        AppUser user = requireOwnOrganization(id);
        boolean oldActive = user.isActive();
        user.setActive(active);
        userRepository.saveAndFlush(user);
        auditService.record(user.getOrganization().getId(), null, AuditEntityType.USER, user.getId(),
                active ? AuditAction.ACTIVATE : AuditAction.DEACTIVATE,
                Map.of("fromActive", oldActive, "toActive", active, "username", user.getUsername()));
        List<Branch> branches = branchAccessRepository.findAllByUserIdOrderByBranchNameAsc(id).stream()
                .map(UserBranchAccess::getBranch).toList();
        return toResponse(user, visibleBranches(user, branches));
    }

    private AppUser requireOwnOrganization(UUID id) {
        AppUser user = userRepository.findById(id).orElseThrow(() -> new UserNotFoundException(id));
        if (!user.getOrganization().getId().equals(currentUser.organizationId())) throw new UserNotFoundException(id);
        return user;
    }

    private Map<UUID, Branch> loadBranches(Set<UUID> ids, UUID organizationId) {
        Map<UUID, Branch> branches = branchRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(Branch::getId, Function.identity()));
        if (branches.size() != ids.size()) throw new InvalidUserBranchException();
        for (Branch branch : branches.values()) {
            if (!branch.getCompany().getOrganization().getId().equals(organizationId)) {
                throw new InvalidUserBranchException();
            }
        }
        return branches;
    }

    private Map<UUID, List<Branch>> branchesByUser(List<AppUser> users) {
        if (users.isEmpty()) return Map.of();
        return branchAccessRepository.findAllByUserIdIn(users.stream().map(AppUser::getId).toList()).stream()
                .collect(Collectors.groupingBy(access -> access.getUser().getId(),
                        Collectors.mapping(UserBranchAccess::getBranch, Collectors.toList())));
    }

    private Collection<Branch> visibleBranches(AppUser user, Collection<Branch> assigned) {
        return user.getRoles().contains(UserRole.ORG_ADMIN)
                ? branchRepository.findAllByCompanyOrganizationIdAndActiveTrueOrderByNameAsc(
                        user.getOrganization().getId()).stream()
                        .filter(branch -> branch.getCompany().isActive()).toList()
                : assigned;
    }

    public static void validatePassword(String password) {
        if (password == null || password.length() < 8 || password.length() > 64
                || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new InvalidPasswordException("Password must be 8-64 characters and fit BCrypt's supported length");
        }
    }

    public static String normalize(String value) { return value.trim().toUpperCase(Locale.ROOT); }
    private static String trimToNull(String value) { return value == null || value.isBlank() ? null : value.trim(); }
    private static UserResponse toResponse(AppUser user, Collection<Branch> branches) {
        List<UserBranchResponse> branchResponses = branches.stream()
                .sorted(Comparator.comparing(Branch::getName).thenComparing(Branch::getId))
                .map(branch -> new UserBranchResponse(branch.getId(), branch.getCode(), branch.getName())).toList();
        return new UserResponse(user.getId(), user.getOrganization().getId(), user.getUsername(), user.getEmail(),
                user.getFirstName(), user.getLastName(), user.isActive(), Set.copyOf(user.getRoles()),
                branchResponses, user.getCreatedAt(), user.getUpdatedAt());
    }
}
