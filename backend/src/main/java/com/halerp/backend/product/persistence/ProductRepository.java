package com.halerp.backend.product.persistence;

import com.halerp.backend.product.domain.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.Collection;

public interface ProductRepository extends JpaRepository<Product, UUID> {
    boolean existsByOrganizationIdAndCode(UUID organizationId, String code);
    Optional<Product> findByOrganizationIdAndCode(UUID organizationId, String code);
    List<Product> findAllByOrganizationIdAndCodeIn(UUID organizationId, Collection<String> codes);
    List<Product> findAllByOrganizationIdOrderByNameAsc(UUID organizationId);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select product from Product product where product.id = :id")
    Optional<Product> findByIdForUpdate(@Param("id") UUID id);
}
