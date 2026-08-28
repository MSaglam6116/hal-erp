package com.halerp.backend.user.persistence;

import com.halerp.backend.user.domain.UserBranchAccess;
import org.springframework.data.jpa.repository.*;

import java.util.*;

public interface UserBranchAccessRepository extends JpaRepository<UserBranchAccess, UUID> {
    boolean existsByUserIdAndBranchId(UUID userId, UUID branchId);
    @EntityGraph(attributePaths = {"branch", "branch.company", "branch.company.organization"})
    List<UserBranchAccess> findAllByUserIdOrderByBranchNameAsc(UUID userId);
    @EntityGraph(attributePaths = "branch")
    List<UserBranchAccess> findAllByUserIdIn(Collection<UUID> userIds);
    void deleteAllByUserId(UUID userId);
}
