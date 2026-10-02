package com.halerp.backend.report.application;

import com.halerp.backend.report.api.dto.ReportPageResponse;
import com.halerp.backend.shared.security.AccessControlService;
import com.halerp.backend.shared.security.CurrentUser;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class ProfitabilityReportService {
    private static final String FILTERED_SALES = """
            filtered_sales as (
              select s.id,s.sale_number,s.sale_date,s.branch_id,s.customer_id,s.total_amount,s.created_at
              from sales s
              where s.organization_id=:org and s.status='COMPLETED'
                and (cast(:fromDate as date) is null or s.sale_date>=cast(:fromDate as date))
                and (cast(:toDate as date) is null or s.sale_date<=cast(:toDate as date))
                and (:allBranches or (:hasAccessibleBranches and s.branch_id in (:branchIds)))
                and (cast(:customerId as uuid) is null or s.customer_id=cast(:customerId as uuid))
                and (cast(:saleNumber as text) is null or lower(s.sale_number) like lower('%'||cast(:saleNumber as text)||'%'))
                and (cast(:productId as uuid) is null or exists(
                  select 1 from sale_items product_filter
                  where product_filter.sale_id=s.id and product_filter.product_id=cast(:productId as uuid)))
            ),
            """;

    private static final String COST_CTES = """
            allocation_roots as (
              select a.id as allocation_id,a.quantity as allocated_quantity,a.lot_id,
                     array[a.lot_id]::uuid[] as path,0 as depth,false as cycle
              from sale_item_lot_allocations a
              join sale_items i on i.id=a.sale_item_id
              join filtered_sales fs on fs.id=i.sale_id
            ),
            lot_path as (
              select ar.allocation_id,ar.allocated_quantity,l.id as lot_id,l.origin_type,
                     l.source_lot_id,l.goods_receipt_item_id,l.opening_unit_cost,ar.path,ar.depth,ar.cycle
              from allocation_roots ar join lots l on l.id=ar.lot_id
              union all
              select lp.allocation_id,lp.allocated_quantity,l.id,l.origin_type,
                     l.source_lot_id,l.goods_receipt_item_id,l.opening_unit_cost,lp.path||l.id,lp.depth+1,l.id=any(lp.path)
              from lot_path lp join lots l on l.id=lp.source_lot_id
              where lp.origin_type='STOCK_TRANSFER' and lp.depth<32 and not lp.cycle
            ),
            terminal_lots as (
              select distinct on (allocation_id) allocation_id,allocated_quantity,origin_type,
                     goods_receipt_item_id,opening_unit_cost,depth,cycle
              from lot_path order by allocation_id,depth desc
            ),
            allocation_cost as (
              select tl.allocation_id,tl.allocated_quantity,
                     case when not tl.cycle and tl.origin_type='GOODS_RECEIPT'
                                   and gri.id is not null and gri.unit_cost is not null and gri.unit_cost>=0
                          then round(tl.allocated_quantity*gri.unit_cost,2)
                          when not tl.cycle and tl.origin_type='OPENING_INVENTORY'
                                   and tl.opening_unit_cost is not null and tl.opening_unit_cost>=0
                          then round(tl.allocated_quantity*tl.opening_unit_cost,2)
                          else 0::numeric end as known_cost,
                     case when not tl.cycle and ((tl.origin_type='GOODS_RECEIPT'
                                   and gri.id is not null and gri.unit_cost is not null and gri.unit_cost>=0)
                                  or (tl.origin_type='OPENING_INVENTORY'
                                   and tl.opening_unit_cost is not null and tl.opening_unit_cost>=0))
                          then 0::numeric else tl.allocated_quantity end as unknown_quantity,
                     case when not tl.cycle and ((tl.origin_type='GOODS_RECEIPT'
                                   and gri.id is not null and gri.unit_cost is not null and gri.unit_cost>=0)
                                  or (tl.origin_type='OPENING_INVENTORY'
                                   and tl.opening_unit_cost is not null and tl.opening_unit_cost>=0))
                          then true else false end as cost_known
              from terminal_lots tl left join goods_receipt_items gri on gri.id=tl.goods_receipt_item_id
            ),
            item_cost as (
              select i.id as item_id,i.sale_id,i.product_id,i.unit,i.quantity,i.line_total,
                     round(coalesce(sum(ac.known_cost),0),2) as known_cost,
                     round(coalesce(sum(ac.unknown_quantity),0)+abs(i.quantity-coalesce(sum(ac.allocated_quantity),0)),3) as incomplete_quantity,
                     (coalesce(sum(ac.allocated_quantity),0)=i.quantity
                       and coalesce(bool_and(ac.cost_known),false)) as cost_complete
              from sale_items i join filtered_sales fs on fs.id=i.sale_id
              left join sale_item_lot_allocations a on a.sale_item_id=i.id
              left join allocation_cost ac on ac.allocation_id=a.id
              group by i.id,i.sale_id,i.product_id,i.unit,i.quantity,i.line_total
            ),
            sale_cost as (
              select fs.id as sale_id,fs.sale_number,fs.sale_date,fs.branch_id,fs.customer_id,
                     fs.total_amount as revenue,fs.created_at,
                     round(coalesce(sum(ic.known_cost),0),2) as known_cost,
                     round(coalesce(sum(ic.incomplete_quantity),0),3) as incomplete_cost_quantity,
                     coalesce(bool_and(ic.cost_complete),false) as cost_complete
              from filtered_sales fs left join item_cost ic on ic.sale_id=fs.id
              group by fs.id,fs.sale_number,fs.sale_date,fs.branch_id,fs.customer_id,
                       fs.total_amount,fs.created_at
            )
            """;

    private static final String WITH_COST = "with recursive " + FILTERED_SALES + COST_CTES;
    private final NamedParameterJdbcTemplate jdbc;
    private final CurrentUser currentUser;
    private final AccessControlService accessControl;

    public ProfitabilityReportService(NamedParameterJdbcTemplate jdbc, CurrentUser currentUser,
                                      AccessControlService accessControl) {
        this.jdbc = jdbc;
        this.currentUser = currentUser;
        this.accessControl = accessControl;
    }

    @Transactional(readOnly = true)
    public ReportPageResponse sales(Map<String, Object> filters, int page, int size) {
        Map<String, Object> parameters = parameters(filters, page, size);
        String costFilter = " where (cast(:costComplete as boolean) is null or sc.cost_complete=cast(:costComplete as boolean))";
        String rows = WITH_COST + """
                select sc.sale_id as "saleId",sc.sale_number as "saleNumber",sc.sale_date as "saleDate",
                       b.id as "branchId",b.code as "branchCode",b.name as "branchName",
                       c.id as "customerId",c.name as "customerName",sc.revenue,sc.known_cost as "knownCost",
                       sc.cost_complete as "costComplete",sc.incomplete_cost_quantity as "incompleteCostQuantity",
                       case when sc.cost_complete then round(sc.revenue-sc.known_cost,2) end as "grossProfit",
                       case when sc.cost_complete and sc.revenue<>0
                            then round((sc.revenue-sc.known_cost)*100/sc.revenue,2) end as "marginPercent"
                from sale_cost sc join branches b on b.id=sc.branch_id join customers c on c.id=sc.customer_id
                """ + costFilter + " order by sc.sale_date desc,sc.created_at desc,sc.sale_id desc";
        String count = WITH_COST + " select count(*) from sale_cost sc" + costFilter;
        String summary = WITH_COST + """
                select count(*) as "completedSaleCount",coalesce(sum(revenue),0) as revenue,
                       coalesce(sum(known_cost),0) as "knownCost",
                       count(*) filter(where cost_complete) as "completeCostSaleCount",
                       count(*) filter(where not cost_complete) as "incompleteCostSaleCount",
                       case when bool_and(cost_complete) then round(sum(revenue-known_cost),2) end as "grossProfit",
                       case when bool_and(cost_complete) and sum(revenue)<>0
                            then round(sum(revenue-known_cost)*100/sum(revenue),2) end as "marginPercent"
                from sale_cost sc
                """ + costFilter;
        return page(rows, count, summary, parameters);
    }

    @Transactional(readOnly = true)
    public ReportPageResponse products(Map<String, Object> filters, int page, int size) {
        Map<String, Object> parameters = parameters(filters, page, size);
        String productRows = """
                select p.id as product_id,p.code as product_code,p.name as product_name,ic.unit,
                       sum(ic.quantity) as quantity_sold,round(sum(ic.line_total),2) as line_revenue,
                       round(sum(ic.known_cost),2) as known_cost,round(sum(ic.incomplete_quantity),3) as incomplete_quantity,
                       bool_and(ic.cost_complete) as cost_complete
                from item_cost ic join products p on p.id=ic.product_id
                where (cast(:productId as uuid) is null or p.id=cast(:productId as uuid))
                  and (cast(:search as text) is null or lower(p.code||' '||p.name) like lower('%'||cast(:search as text)||'%'))
                group by p.id,p.code,p.name,ic.unit
                """;
        String grouped = "grouped as (" + productRows + ") ";
        String rows = WITH_COST + "," + grouped + """
                select product_id as "productId",product_code as "productCode",product_name as "productName",unit,
                       quantity_sold as "quantitySold",line_revenue as "lineRevenue",known_cost as "knownCost",
                       cost_complete as "costComplete",incomplete_quantity as "incompleteCostQuantity",
                       case when cost_complete then round(line_revenue-known_cost,2) end as "grossProfit",
                       case when cost_complete and line_revenue<>0
                            then round((line_revenue-known_cost)*100/line_revenue,2) end as "marginPercent"
                from grouped order by product_code,product_name,unit,product_id
                """;
        String count = WITH_COST + "," + grouped + "select count(*) from grouped";
        String summary = WITH_COST + "," + grouped + """
                select count(*) as "productUnitCount",coalesce(sum(quantity_sold),0) as "quantitySold",
                       coalesce(sum(line_revenue),0) as "lineRevenue",coalesce(sum(known_cost),0) as "knownCost",
                       count(*) filter(where cost_complete) as "completeCostGroupCount",
                       count(*) filter(where not cost_complete) as "incompleteCostGroupCount",
                       case when bool_and(cost_complete) then round(sum(line_revenue-known_cost),2) end as "grossProfit",
                       case when bool_and(cost_complete) and sum(line_revenue)<>0
                            then round(sum(line_revenue-known_cost)*100/sum(line_revenue),2) end as "marginPercent"
                from grouped
                """;
        return page(rows, count, summary, parameters);
    }

    @Transactional(readOnly = true)
    public ReportPageResponse customers(Map<String, Object> filters, int page, int size) {
        Map<String, Object> parameters = parameters(filters, page, size);
        String customerRows = """
                select c.id as customer_id,c.name as customer_name,count(*) as completed_sale_count,
                       round(sum(sc.revenue),2) as revenue,round(sum(sc.known_cost),2) as known_cost,
                       count(*) filter(where sc.cost_complete) as complete_count,
                       count(*) filter(where not sc.cost_complete) as incomplete_count,
                       round(sum(sc.incomplete_cost_quantity),3) as incomplete_quantity,
                       bool_and(sc.cost_complete) as cost_complete
                from sale_cost sc join customers c on c.id=sc.customer_id
                where (cast(:search as text) is null or lower(c.name) like lower('%'||cast(:search as text)||'%'))
                group by c.id,c.name
                """;
        String grouped = "grouped as (" + customerRows + ") ";
        String rows = WITH_COST + "," + grouped + """
                select customer_id as "customerId",customer_name as "customerName",
                       completed_sale_count as "completedSaleCount",revenue,known_cost as "knownCost",
                       complete_count as "completeCostSaleCount",incomplete_count as "incompleteCostSaleCount",
                       cost_complete as "costComplete",incomplete_quantity as "incompleteCostQuantity",
                       case when cost_complete then round(revenue-known_cost,2) end as "grossProfit",
                       case when cost_complete and revenue<>0 then round((revenue-known_cost)*100/revenue,2) end as "marginPercent"
                from grouped order by customer_name,customer_id
                """;
        String count = WITH_COST + "," + grouped + "select count(*) from grouped";
        String summary = WITH_COST + "," + grouped + """
                select count(*) as "customerCount",coalesce(sum(completed_sale_count),0) as "completedSaleCount",
                       coalesce(sum(revenue),0) as revenue,coalesce(sum(known_cost),0) as "knownCost",
                       coalesce(sum(complete_count),0) as "completeCostSaleCount",
                       coalesce(sum(incomplete_count),0) as "incompleteCostSaleCount",
                       case when bool_and(cost_complete) then round(sum(revenue-known_cost),2) end as "grossProfit",
                       case when bool_and(cost_complete) and sum(revenue)<>0
                            then round(sum(revenue-known_cost)*100/sum(revenue),2) end as "marginPercent"
                from grouped
                """;
        return page(rows, count, summary, parameters);
    }

    private Map<String, Object> parameters(Map<String, Object> source, int page, int size) {
        if (source.get("fromDate") instanceof LocalDate from && source.get("toDate") instanceof LocalDate to
                && from.isAfter(to)) throw new InvalidReportRequestException("Başlangıç tarihi bitiş tarihinden sonra olamaz.");
        Map<String, Object> result = new HashMap<>(source);
        var scope = accessControl.branchScope((java.util.UUID) source.get("branchId"));
        result.put("org", currentUser.organizationId());
        result.put("allBranches", scope.organizationWide());
        result.put("hasAccessibleBranches", scope.hasAccessibleBranches());
        result.put("branchIds", scope.branchIds());
        result.put("limit", Math.min(Math.max(size, 1), 100));
        result.put("offset", Math.max(page, 0) * (int) result.get("limit"));
        return result;
    }

    private ReportPageResponse page(String rowsSql, String countSql, String summarySql,
                                    Map<String, Object> parameters) {
        int size = (int) parameters.get("limit");
        int number = (int) parameters.get("offset") / size;
        List<Map<String, Object>> rows = ReportRowValues.normalize(jdbc.queryForList(rowsSql + " limit :limit offset :offset", parameters));
        long total = jdbc.queryForObject(countSql, parameters, Long.class);
        Map<String, Object> summary = ReportRowValues.normalize(jdbc.queryForMap(summarySql, parameters));
        int totalPages = (int) Math.ceil((double) total / size);
        return new ReportPageResponse(rows, number, size, total, totalPages, number == 0,
                number + 1 >= totalPages, summary);
    }
}
