package com.halerp.backend.product.persistence;

import com.halerp.backend.product.domain.Product;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ProductRepository extends JpaRepository<Product, UUID> {
    boolean existsByOrganizationIdAndCode(UUID organizationId, String code);
    List<Product> findAllByOrganizationIdOrderByNameAsc(UUID organizationId);
}
