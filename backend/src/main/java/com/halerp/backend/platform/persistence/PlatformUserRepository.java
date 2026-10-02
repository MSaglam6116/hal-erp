package com.halerp.backend.platform.persistence;

import com.halerp.backend.platform.domain.PlatformUser;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

import java.util.Optional;
import java.util.UUID;

public interface PlatformUserRepository extends JpaRepository<PlatformUser, UUID> {
    Optional<PlatformUser> findByUsername(String username);
    boolean existsByUsername(String username);
    @Override
    Optional<PlatformUser> findById(UUID id);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select user from PlatformUser user where user.id = :id")
    Optional<PlatformUser> findByIdForUpdate(@Param("id") UUID id);
}
