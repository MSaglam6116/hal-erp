package com.halerp.backend.financial.persistence;

import com.halerp.backend.financial.domain.CustomerCollection;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.util.*;

public interface CustomerCollectionRepository extends JpaRepository<CustomerCollection, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select collection from CustomerCollection collection where collection.id = :id")
    Optional<CustomerCollection> findByIdForUpdate(@Param("id") UUID id);
}
