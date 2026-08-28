package com.halerp.backend.inventory.persistence;
import com.halerp.backend.inventory.domain.StockAdjustment;
import org.springframework.data.jpa.repository.*;
import jakarta.persistence.LockModeType;
import org.springframework.data.repository.query.Param;
import java.util.*;
public interface StockAdjustmentRepository extends JpaRepository<StockAdjustment, UUID> {
    boolean existsByProductId(UUID productId);
    @Override @EntityGraph(attributePaths = {"branch", "product", "createdBy"}) Optional<StockAdjustment> findById(UUID id);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @EntityGraph(attributePaths = {"organization", "branch", "product", "createdBy"})
    @Query("select adjustment from StockAdjustment adjustment where adjustment.id = :id")
    Optional<StockAdjustment> findByIdForUpdate(@Param("id") UUID id);
}
