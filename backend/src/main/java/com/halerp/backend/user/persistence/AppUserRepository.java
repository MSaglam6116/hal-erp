package com.halerp.backend.user.persistence;

import com.halerp.backend.user.domain.AppUser;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

import java.util.*;

public interface AppUserRepository extends JpaRepository<AppUser, UUID> {
    @EntityGraph(attributePaths = "roles")
    Optional<AppUser> findByOrganizationIdAndUsername(UUID organizationId, String username);
    boolean existsByOrganizationIdAndUsername(UUID organizationId, String username);
    boolean existsByOrganizationId(UUID organizationId);
    @EntityGraph(attributePaths = "roles")
    List<AppUser> findAllByOrganizationIdOrderByUsernameAsc(UUID organizationId);
    @Override @EntityGraph(attributePaths = {"roles", "organization"})
    Optional<AppUser> findById(UUID id);
    @Lock(LockModeType.PESSIMISTIC_WRITE) @EntityGraph(attributePaths = {"roles", "organization"})
    @Query("select user from AppUser user where user.id = :id")
    Optional<AppUser> findByIdForUpdate(@Param("id") UUID id);
    @Query("select count(distinct user.id) from AppUser user join user.roles role where user.organization.id = :organizationId and user.active = true and role = com.halerp.backend.user.domain.UserRole.ORG_ADMIN")
    long countActiveOrganizationAdmins(@Param("organizationId") UUID organizationId);
    long countByOrganizationId(UUID organizationId);
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update AppUser user set user.securityVersion = user.securityVersion + 1 where user.organization.id = :organizationId")
    int invalidateOrganizationSessions(@Param("organizationId") UUID organizationId);
    @Query("select user.organization.id as organizationId, count(user.id) as count from AppUser user group by user.organization.id")
    List<OrganizationUserCount> countAllByOrganization();

    interface OrganizationUserCount {
        UUID getOrganizationId();
        long getCount();
    }
}
