package com.halerp.backend.hks.persistence;

import com.halerp.backend.hks.domain.HksAccount;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface HksAccountRepository extends JpaRepository<HksAccount, UUID> {
    Optional<HksAccount> findByIdAndOrganizationId(UUID id, UUID organizationId);
    boolean existsByIdAndOrganizationId(UUID id, UUID organizationId);
    List<HksAccount> findAllByOrganizationIdOrderByLabelAsc(UUID organizationId);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select account from HksAccount account where account.id=:id and account.organization.id=:organizationId")
    Optional<HksAccount> findByIdForUpdate(@Param("id") UUID id, @Param("organizationId") UUID organizationId);
}
