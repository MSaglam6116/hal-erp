package com.halerp.backend.user.application;

import com.halerp.backend.shared.validation.InputRules;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.AuditAction;
import com.halerp.backend.audit.domain.AuditEntityType;
import com.halerp.backend.organization.domain.Branch;
import com.halerp.backend.organization.persistence.BranchRepository;
import com.halerp.backend.organization.persistence.OrganizationRepository;
import com.halerp.backend.shared.security.CurrentUser;
import com.halerp.backend.user.api.dto.*;
import com.halerp.backend.user.domain.*;
import com.halerp.backend.user.persistence.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class UserService {
    private static final Set<UserRole> ORGANIZATION_ROLES = EnumSet.of(
            UserRole.ORG_ADMIN, UserRole.MANAGER, UserRole.SALES, UserRole.RECEIVING, UserRole.CASHIER);
    private final AppUserRepository userRepository;
    private final UserBranchAccessRepository branchAccessRepository;
    private final BranchRepository branchRepository;
    private final OrganizationRepository organizationRepository;
    private final PasswordEncoder passwordEncoder;
    private final CurrentUser currentUser;
    private final AuditService auditService;

    public UserService(AppUserRepository userRepository, UserBranchAccessRepository branchAccessRepository,
                       BranchRepository branchRepository, OrganizationRepository organizationRepository,
                       PasswordEncoder passwordEncoder, CurrentUser currentUser,
                       AuditService auditService) {
        this.userRepository = userRepository;
        this.branchAccessRepository = branchAccessRepository;
        this.branchRepository = branchRepository;
        this.organizationRepository = organizationRepository;
        this.passwordEncoder = passwordEncoder;
        this.currentUser = currentUser;
        this.auditService = auditService;
    }

    @Transactional
    public UserResponse create(CreateUserRequest request) {
        requireOrganizationAdministrator();
        validateOrganizationRoles(request.roles());
        UUID organizationId = currentUser.organizationId();
        String username = normalize(request.username());
        validatePassword(request.password(), username);
        if (userRepository.existsByOrganizationIdAndUsername(organizationId, username)) {
            throw new DuplicateUsernameException(username);
        }
        Map<UUID, Branch> branches = loadBranches(request.branchIds(), organizationId, Set.of());
        AppUser user = new AppUser(currentUser.organization(), username, InputRules.normalizeEmail(request.email()),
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
        return toResponse(user, branches.values(), visibleBranches(user, branches.values()));
    }

    @Transactional(readOnly = true)
    public List<UserResponse> findAll() {
        List<AppUser> users = userRepository.findAllByOrganizationIdOrderByUsernameAsc(currentUser.organizationId());
        Map<UUID, List<Branch>> branches = branchesByUser(users);
        List<Branch> allActiveBranches = branchRepository
                .findAllByCompanyOrganizationIdAndActiveTrueOrderByNameAsc(currentUser.organizationId()).stream()
                .filter(branch -> branch.getCompany().isActive()).toList();
        return users.stream().map(user -> { List<Branch> assigned=branches.getOrDefault(user.getId(),List.of());
            return toResponse(user, assigned, user.getRoles().contains(UserRole.ORG_ADMIN)
                    ? allActiveBranches
                    : assigned.stream().filter(branch -> branch.isActive() && branch.getCompany().isActive()).toList());
        }).toList();
    }

    @Transactional(readOnly = true)
    public UserResponse findById(UUID id) {
        AppUser user = requireOwnOrganization(id);
        List<Branch> branches = branchAccessRepository.findAllByUserIdOrderByBranchNameAsc(id).stream()
                .map(UserBranchAccess::getBranch).toList();
        return toResponse(user, branches, visibleBranches(user, branches));
    }

    @Transactional
    public UserResponse updateActive(UUID id, boolean active) {
        requireOrganizationAdministrator();
        lockOrganization();
        AppUser user = requireOwnOrganizationForUpdate(id);
        if (!active && id.equals(currentUser.userId())) throw new UserAccessConflictException(
                "Kendi hesabınızı pasife alamazsınız.");
        if (!active && user.isActive() && user.getRoles().contains(UserRole.ORG_ADMIN)) requireAnotherActiveAdmin();
        boolean oldActive = user.isActive();
        user.setActive(active);
        userRepository.saveAndFlush(user);
        auditService.record(user.getOrganization().getId(), null, AuditEntityType.USER, user.getId(),
                active ? AuditAction.ACTIVATE : AuditAction.DEACTIVATE,
                Map.of("fromActive", oldActive, "toActive", active, "username", user.getUsername()));
        List<Branch> branches = branchAccessRepository.findAllByUserIdOrderByBranchNameAsc(id).stream()
                .map(UserBranchAccess::getBranch).toList();
        return toResponse(user, branches, visibleBranches(user, branches));
    }

    @Transactional
    public UserResponse updateAccess(UUID id, UpdateUserAccessRequest request) {
        requireOrganizationAdministrator();
        validateOrganizationRoles(request.roles());
        lockOrganization();
        AppUser user = requireOwnOrganizationForUpdate(id);
        if (id.equals(currentUser.userId())) throw new UserAccessConflictException(
                "Kendi yönetici rolünüzü veya erişim yetkilerinizi bu işlem üzerinden değiştiremezsiniz.");
        Set<UserRole> oldRoles = Set.copyOf(user.getRoles());
        List<UserBranchAccess> oldAssignments = branchAccessRepository.findAllByUserIdOrderByBranchNameAsc(id);
        Set<UUID> oldBranchIds = oldAssignments.stream().map(row -> row.getBranch().getId()).collect(Collectors.toSet());
        Map<UUID, Branch> requested = loadBranches(request.branchIds(), currentUser.organizationId(), oldBranchIds);
        if (user.isActive() && oldRoles.contains(UserRole.ORG_ADMIN)
                && !request.roles().contains(UserRole.ORG_ADMIN)) requireAnotherActiveAdmin();
        user.replaceRoles(request.roles());
        branchAccessRepository.deleteAllByUserId(id);
        branchAccessRepository.flush();
        branchAccessRepository.saveAll(request.branchIds().stream()
                .map(branchId -> new UserBranchAccess(user, requested.get(branchId))).toList());
        branchAccessRepository.flush();
        userRepository.saveAndFlush(user);
        Set<UUID> added = new HashSet<>(request.branchIds()); added.removeAll(oldBranchIds);
        Set<UUID> removed = new HashSet<>(oldBranchIds); removed.removeAll(request.branchIds());
        auditService.record(currentUser.organizationId(), null, AuditEntityType.USER, id,
                AuditAction.ACCESS_UPDATE, Map.of("oldRoles", sorted(oldRoles), "newRoles", sorted(request.roles()),
                        "addedBranchIds", sortedIds(added), "removedBranchIds", sortedIds(removed)));
        List<Branch> assigned = requested.values().stream().toList();
        return toResponse(user, assigned, visibleBranches(user, assigned));
    }

    @Transactional
    public UserResponse updateProfile(UUID id, UpdateUserProfileRequest request) {
        requireOrganizationAdministrator();
        lockOrganization();
        AppUser user = requireOwnOrganizationForUpdate(id);
        String email = InputRules.normalizeEmail(request.email());
        String firstName = request.firstName().trim();
        String lastName = request.lastName().trim();
        List<String> changedFields = new ArrayList<>();
        if (!Objects.equals(user.getEmail(), email)) changedFields.add("email");
        if (!user.getFirstName().equals(firstName)) changedFields.add("firstName");
        if (!user.getLastName().equals(lastName)) changedFields.add("lastName");
        user.updateProfile(email, firstName, lastName);
        userRepository.saveAndFlush(user);
        auditService.record(currentUser.organizationId(), null, AuditEntityType.USER, id, AuditAction.UPDATE,
                Map.of("username", user.getUsername(), "changedFields", changedFields));
        List<Branch> branches = branchAccessRepository.findAllByUserIdOrderByBranchNameAsc(id).stream()
                .map(UserBranchAccess::getBranch).toList();
        return toResponse(user, branches, visibleBranches(user, branches));
    }

    @Transactional
    public void resetPassword(UUID id, String newPassword) {
        requireOrganizationAdministrator();
        lockOrganization();
        AppUser user = requireOwnOrganizationForUpdate(id);
        if (id.equals(currentUser.userId())) throw new UserAccessConflictException(
                "Kendi şifrenizi profil güvenliği ekranından değiştirin.");
        validatePassword(newPassword, user.getUsername());
        user.changePassword(passwordEncoder.encode(newPassword));
        userRepository.saveAndFlush(user);
        auditService.record(currentUser.organizationId(), null, AuditEntityType.USER, id,
                AuditAction.PASSWORD_RESET, Map.of("username", user.getUsername()));
    }

    private AppUser requireOwnOrganization(UUID id) {
        AppUser user = userRepository.findById(id).orElseThrow(() -> new UserNotFoundException(id));
        if (!user.getOrganization().getId().equals(currentUser.organizationId())) throw new UserNotFoundException(id);
        return user;
    }

    private AppUser requireOwnOrganizationForUpdate(UUID id) {
        AppUser user = userRepository.findByIdForUpdate(id).orElseThrow(() -> new UserNotFoundException(id));
        if (!user.getOrganization().getId().equals(currentUser.organizationId())) throw new AccessDeniedException("Access denied");
        return user;
    }

    private void lockOrganization() {
        organizationRepository.findByIdForUpdate(currentUser.organizationId())
                .orElseThrow(() -> new AccessDeniedException("Access denied"));
    }

    private void requireAnotherActiveAdmin() {
        if (userRepository.countActiveOrganizationAdmins(currentUser.organizationId()) <= 1) {
            throw new UserAccessConflictException("Organizasyonda en az bir aktif ORG_ADMIN kullanıcısı bulunmalıdır.");
        }
    }

    private Map<UUID, Branch> loadBranches(Set<UUID> ids, UUID organizationId, Set<UUID> existingIds) {
        Map<UUID, Branch> branches = branchRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(Branch::getId, Function.identity()));
        if (branches.size() != ids.size()) throw new InvalidUserBranchException();
        for (Branch branch : branches.values()) {
            if (!branch.getCompany().getOrganization().getId().equals(organizationId)) {
                throw new AccessDeniedException("Access denied");
            }
            if ((!branch.isActive() || !branch.getCompany().isActive()) && !existingIds.contains(branch.getId()))
                throw new UserAccessConflictException("Pasif şube yeni erişim atamasında kullanılamaz.");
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
                : assigned.stream().filter(branch -> branch.isActive() && branch.getCompany().isActive()).toList();
    }

    private void requireOrganizationAdministrator() {
        if (!currentUser.hasRole(UserRole.ORG_ADMIN)) throw new AccessDeniedException("Access denied");
    }

    private static void validateOrganizationRoles(Set<UserRole> roles) {
        if (roles == null || roles.isEmpty() || !ORGANIZATION_ROLES.containsAll(roles)) {
            throw new UserAccessConflictException("Organizasyon kullanıcısına geçersiz rol atanamaz.");
        }
    }

    public static void validatePassword(String password) { validatePassword(password, null); }

    public static void validatePassword(String password, String username) {
        String violation = com.halerp.backend.shared.validation.PasswordPolicy.violation(password, username);
        if (violation != null) throw new InvalidPasswordException(violation);
    }

    public static String normalize(String value) { return value.trim().toUpperCase(Locale.ROOT); }
    private static String trimToNull(String value) { return value == null || value.isBlank() ? null : value.trim(); }
    private static UserResponse toResponse(AppUser user, Collection<Branch> assigned, Collection<Branch> effective) {
        List<UserBranchResponse> assignedResponses = branchResponses(assigned);
        List<UserBranchResponse> effectiveResponses = branchResponses(effective);
        return new UserResponse(user.getId(), user.getOrganization().getId(), user.getUsername(), user.getEmail(),
                user.getFirstName(), user.getLastName(), user.isActive(), Set.copyOf(user.getRoles()),
                assignedResponses, effectiveResponses, user.getCreatedAt(), user.getUpdatedAt());
    }
    private static List<UserBranchResponse> branchResponses(Collection<Branch> branches) {
        return branches.stream()
                .sorted(Comparator.comparing(Branch::getName).thenComparing(Branch::getId))
                .map(branch -> new UserBranchResponse(branch.getId(), branch.getCode(), branch.getName())).toList();
    }
    private static List<String> sorted(Collection<UserRole> roles) { return roles.stream().map(Enum::name).sorted().toList(); }
    private static List<String> sortedIds(Collection<UUID> ids) { return ids.stream().map(UUID::toString).sorted().toList(); }
}
