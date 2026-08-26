package com.halerp.backend.user.persistence;

import com.halerp.backend.user.domain.AppUser;
import org.springframework.data.jpa.repository.*;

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
}
