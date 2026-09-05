package com.halerp.backend.onboarding.application;

import com.halerp.backend.onboarding.api.dto.OnboardingReconciliationResponse;
import com.halerp.backend.onboarding.domain.ImportType;
import com.halerp.backend.shared.security.CurrentUser;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;

@Service
public class OnboardingReconciliationService {
    private final NamedParameterJdbcTemplate jdbc;private final CurrentUser current;
    public OnboardingReconciliationService(NamedParameterJdbcTemplate jdbc,CurrentUser current){this.jdbc=jdbc;this.current=current;}
    @Transactional(readOnly=true)
    public OnboardingReconciliationResponse get(){
        Map<String,Object> p=Map.of("org",current.organizationId());EnumMap<ImportType,OnboardingReconciliationResponse.RowTotals> imports=new EnumMap<>(ImportType.class);
        jdbc.query("""
          select b.import_type,
            count(*) filter(where r.result='IMPORTED') imported,
            count(*) filter(where r.result='MATCHED_EXISTING') matched,
            count(*) filter(where r.result='SKIPPED') skipped,
            count(*) filter(where r.result in('INVALID','DUPLICATE','FAILED')) invalid
          from import_batches b join import_rows r on r.batch_id=b.id where b.organization_id=:org
          group by b.import_type
          """,p,rs->{imports.put(ImportType.valueOf(rs.getString("import_type")),new OnboardingReconciliationResponse.RowTotals(rs.getLong("imported"),rs.getLong("matched"),rs.getLong("skipped"),rs.getLong("invalid")));});
        for(ImportType type:ImportType.values())imports.putIfAbsent(type,new OnboardingReconciliationResponse.RowTotals(0,0,0,0));
        BigDecimal customer=amount(ImportType.CUSTOMER_OPENING_BALANCE,p),producer=amount(ImportType.PRODUCER_OPENING_BALANCE,p);
        List<OnboardingReconciliationResponse.InventoryTotals> inventory=jdbc.query("""
          select o.unit,
            coalesce(sum(o.quantity),0) total,
            coalesce(sum(o.quantity) filter(where o.unit_cost is not null),0) known,
            coalesce(sum(o.quantity) filter(where o.unit_cost is null),0) unknown
          from opening_inventory_records o
          where o.organization_id=:org and o.status='ACTIVE'
          group by o.unit order by o.unit
          """,p,(rs,n)->new OnboardingReconciliationResponse.InventoryTotals(rs.getString("unit"),rs.getBigDecimal("total"),rs.getBigDecimal("known"),rs.getBigDecimal("unknown")));
        return new OnboardingReconciliationResponse(Map.copyOf(imports),customer,producer,inventory,"Kasa ve hesapların açılış ve güncel bakiyeleri Kasa ve Hesaplar ekranından doğrulanır.");
    }
    private BigDecimal amount(ImportType type,Map<String,Object> p){Map<String,Object> values=new HashMap<>(p);values.put("type",type.name());values.put("reversalType",type.name()+"_REVERSAL");return jdbc.queryForObject("""
      select coalesce(sum(m.amount),0)
      from import_batches b
      join import_rows r on r.batch_id=b.id
      join financial_movements original on original.id=r.imported_entity_id
      join financial_movements m on m.id=original.id or m.reversal_of_movement_id=original.id
      where b.organization_id=:org and original.organization_id=:org and m.organization_id=:org
        and b.import_type=:type and r.result='IMPORTED'
        and original.movement_type=:type and m.movement_type in (:type,:reversalType)
      """,values,BigDecimal.class);}
}
