package com.halerp.backend.producer.persistence;

import com.halerp.backend.producer.domain.Producer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProducerRepository extends JpaRepository<Producer, UUID> {
    List<Producer> findAllByOrganizationIdOrderByNameAsc(UUID organizationId);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select producer from Producer producer where producer.id = :id")
    Optional<Producer> findByIdForUpdate(@Param("id") UUID id);
}
