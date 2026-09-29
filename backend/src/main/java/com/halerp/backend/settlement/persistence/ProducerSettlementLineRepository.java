package com.halerp.backend.settlement.persistence;

import com.halerp.backend.settlement.domain.ProducerSettlementLine;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface ProducerSettlementLineRepository extends JpaRepository<ProducerSettlementLine, UUID> {
    List<ProducerSettlementLine> findAllBySettlement_IdOrderByCreatedAtAsc(UUID settlementId);

    /** Currently active lines whose underlying allocation is one of the given ids - used by the Sale cancellation hook. */
    List<ProducerSettlementLine> findAllBySaleItemLotAllocation_IdInAndActiveTrue(Collection<UUID> saleItemLotAllocationIds);

    @Query("""
            select distinct line.saleItemLotAllocation.saleItem.sale.id
              from ProducerSettlementLine line
             where line.settlement.id = :settlementId and line.active = true
             order by line.saleItemLotAllocation.saleItem.sale.id
            """)
    List<UUID> findActiveSaleIdsBySettlementId(@Param("settlementId") UUID settlementId);

    @Query(value = """
            select count(*) from producer_settlement_lines psl
              join sale_item_lot_allocations sila on sila.id = psl.sale_item_lot_allocation_id
              join lots l on l.id = sila.lot_id
             where psl.settlement_id = :settlementId and psl.active
               and (l.organization_id <> :organizationId or l.branch_id <> :branchId
                    or l.acquisition_type <> 'CONSIGNMENT' or l.producer_id is distinct from :producerId)
            """, nativeQuery = true)
    long countInvalidActiveClaims(@Param("settlementId") UUID settlementId,
            @Param("organizationId") UUID organizationId, @Param("branchId") UUID branchId,
            @Param("producerId") UUID producerId);

    /** Hard delete: only ever called against a DRAFT settlement's own lines, which post nothing and are freely disposable. */
    void deleteAllBySettlement_Id(UUID settlementId);

    /**
     * Ids of physical FIFO consignment sale allocations (see {@code SaleItemLotAllocation}) for this
     * producer/branch that are backed by a CONSIGNMENT-acquisition lot, whose sale is COMPLETED and
     * on or before the cutoff date, and that are not currently claimed by any other active settlement
     * line - i.e. eligible for a new settlement. Reuses the existing physical FIFO ledger as-is;
     * never a new parallel allocation mechanism. Scoped to one branch, matching the settlement's own
     * branch and the fact that {@code SaleService} only ever allocates a sale against lots in the
     * sale's own branch (so filtering by the lot's branch is equivalent to filtering by the sale's).
     */
    @Query(value = """
            select sila.id from sale_item_lot_allocations sila
              join lots l on l.id = sila.lot_id
              join sale_items si on si.id = sila.sale_item_id
              join sales s on s.id = si.sale_id
             where l.organization_id = :organizationId
               and l.branch_id = :branchId
               and l.producer_id = :producerId
               and l.acquisition_type = 'CONSIGNMENT'
               and s.status = 'COMPLETED'
               and s.sale_date <= :cutoffDate
               and not exists (
                   select 1 from producer_settlement_lines psl
                    where psl.sale_item_lot_allocation_id = sila.id and psl.active
               )
             order by s.sale_date, sila.id
            """, nativeQuery = true)
    List<UUID> findEligibleAllocationIds(@Param("organizationId") UUID organizationId, @Param("branchId") UUID branchId,
            @Param("producerId") UUID producerId, @Param("cutoffDate") LocalDate cutoffDate);
}
