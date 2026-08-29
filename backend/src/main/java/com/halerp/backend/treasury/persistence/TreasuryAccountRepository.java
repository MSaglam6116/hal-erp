package com.halerp.backend.treasury.persistence;
import com.halerp.backend.treasury.domain.*; import jakarta.persistence.LockModeType; import org.springframework.data.jpa.repository.*; import org.springframework.data.repository.query.Param; import java.util.*;
public interface TreasuryAccountRepository extends JpaRepository<TreasuryAccount,UUID> {
 boolean existsByOrganizationIdAndCode(UUID organizationId,String code);
 @EntityGraph(attributePaths={"branch","branch.company"}) List<TreasuryAccount> findAllByOrganizationIdOrderByNameAsc(UUID organizationId);
 @Lock(LockModeType.PESSIMISTIC_WRITE) @EntityGraph(attributePaths={"organization","branch"}) @Query("select a from TreasuryAccount a where a.id=:id") Optional<TreasuryAccount> findByIdForUpdate(@Param("id") UUID id);
 @Lock(LockModeType.PESSIMISTIC_WRITE) @Query(value="select * from treasury_accounts where id in (:ids) order by id::text",nativeQuery=true) List<TreasuryAccount> findAllByIdForUpdate(@Param("ids") Collection<UUID> ids);
}
