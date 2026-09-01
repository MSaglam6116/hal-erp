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
          select r.normalized_data->>'unit' unit,
            coalesce(sum((replace(r.normalized_data->>'quantity',',','.'))::numeric),0) total,
            coalesce(sum((replace(r.normalized_data->>'quantity',',','.'))::numeric) filter(where nullif(r.normalized_data->>'unit_cost','') is not null),0) known,
            coalesce(sum((replace(r.normalized_data->>'quantity',',','.'))::numeric) filter(where nullif(r.normalized_data->>'unit_cost','') is null),0) unknown
          from import_batches b join import_rows r on r.batch_id=b.id
          where b.organization_id=:org and b.import_type='OPENING_INVENTORY' and r.result='IMPORTED'
          group by r.normalized_data->>'unit' order by unit
          """,p,(rs,n)->new OnboardingReconciliationResponse.InventoryTotals(rs.getString("unit"),rs.getBigDecimal("total"),rs.getBigDecimal("known"),rs.getBigDecimal("unknown")));
        return new OnboardingReconciliationResponse(Map.copyOf(imports),customer,producer,inventory,"Kasa ve hesapların açılış ve güncel bakiyeleri Kasa ve Hesaplar ekranından doğrulanır.");
    }
    private BigDecimal amount(ImportType type,Map<String,Object> p){Map<String,Object> values=new HashMap<>(p);values.put("type",type.name());return jdbc.queryForObject("""
      select coalesce(sum((replace(r.normalized_data->>'amount',',','.'))::numeric),0)
      from import_batches b join import_rows r on r.batch_id=b.id
      where b.organization_id=:org and b.import_type=:type and r.result='IMPORTED'
      """,values,BigDecimal.class);}
}
