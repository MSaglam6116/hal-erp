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
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.EntityGraph;

public interface ProductRepository extends JpaRepository<Product, UUID> {
    @EntityGraph(attributePaths={"officialVariant","officialVariant.product"})
    List<Product> findAllByOrganizationIdAndOfficialVariantIsNotNull(UUID organizationId);
    Optional<Product> findByOrganizationIdAndOfficialVariantId(UUID organizationId, UUID officialVariantId);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select product from Product product where product.organization.id=:organizationId and product.officialVariant.id=:officialVariantId")
    Optional<Product> findByOrganizationIdAndOfficialVariantIdForUpdate(
            @Param("organizationId") UUID organizationId, @Param("officialVariantId") UUID officialVariantId);
    boolean existsByOrganizationIdAndCode(UUID organizationId, String code);
    Optional<Product> findByOrganizationIdAndCode(UUID organizationId, String code);
    List<Product> findAllByOrganizationIdAndCodeIn(UUID organizationId, Collection<String> codes);
    @EntityGraph(attributePaths={"category","variety","grade","officialVariant","officialVariant.product"})
    List<Product> findAllByOrganizationIdOrderByNameAsc(UUID organizationId);
    @EntityGraph(attributePaths={"category","variety","grade","officialVariant","officialVariant.product"})
    @Query("""
        select product from Product product
        where product.organization.id=:organizationId
          and (:active is null or product.active=:active)
          and (:categoryId is null or product.category.id=:categoryId)
          and (:varietyId is null or product.variety.id=:varietyId)
          and (:gradeId is null or product.grade.id=:gradeId)
          and (:search='' or product.searchText like concat('%',:search,'%'))
        order by product.name asc,product.code asc,product.id asc
        """)
    Page<Product> searchCatalog(@Param("organizationId")UUID organizationId,@Param("search")String search,
            @Param("categoryId")UUID categoryId,@Param("varietyId")UUID varietyId,@Param("gradeId")UUID gradeId,
            @Param("active")Boolean active,Pageable pageable);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select product from Product product where product.id = :id")
    Optional<Product> findByIdForUpdate(@Param("id") UUID id);
}
