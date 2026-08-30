package com.halerp.backend.report.application;

import com.halerp.backend.shared.security.AccessControlService;
import com.halerp.backend.shared.security.CurrentUser;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ProfitabilityReportServiceTests {
 private final NamedParameterJdbcTemplate jdbc=mock(NamedParameterJdbcTemplate.class);private final CurrentUser current=mock(CurrentUser.class);private final AccessControlService access=mock(AccessControlService.class);private final ProfitabilityReportService reports=new ProfitabilityReportService(jdbc,current,access);
 @Test void salesQueryIsCycleBoundedDuplicateSafeAndServerPaginated(){stub();var result=reports.sales(ProfitabilityReportPostgresTests.parameters(),-1,1000);assertThat(result.number()).isZero();assertThat(result.size()).isEqualTo(100);assertThat(result.totalElements()).isEqualTo(1);assertThat(result.totalPages()).isEqualTo(1);var sql=org.mockito.ArgumentCaptor.forClass(String.class);org.mockito.ArgumentCaptor<Map> values=org.mockito.ArgumentCaptor.forClass(Map.class);verify(jdbc).queryForList(sql.capture(),values.capture());assertThat(sql.getValue()).contains("with recursive","lp.depth<32","not lp.cycle","exists(","order by sc.sale_date desc,sc.created_at desc,sc.sale_id desc","limit :limit offset :offset");assertThat(values.getValue().get("limit")).isEqualTo(100);assertThat(values.getValue().get("offset")).isEqualTo(0);var summary=org.mockito.ArgumentCaptor.forClass(String.class);verify(jdbc).queryForMap(summary.capture(),anyMap());assertThat(summary.getValue()).doesNotContain("limit :limit","offset :offset").contains("bool_and(cost_complete)");}
 @Test void productQueryUsesLineRevenueAndNeverSaleTotalOrCharges(){stub();reports.products(ProfitabilityReportPostgresTests.parameters(),0,25);var sql=org.mockito.ArgumentCaptor.forClass(String.class);verify(jdbc).queryForList(sql.capture(),anyMap());assertThat(sql.getValue()).contains("sum(ic.line_total)").doesNotContain("sale_charges","charge_total");}
 private void stub(){UUID organizationId=UUID.randomUUID();when(current.organizationId()).thenReturn(organizationId);when(access.branchScope(any())).thenReturn(new AccessControlService.BranchScope(true,true,List.of(organizationId)));when(jdbc.queryForList(anyString(),anyMap())).thenReturn(List.of(Map.of("costComplete",false)));when(jdbc.queryForObject(anyString(),anyMap(),eq(Long.class))).thenReturn(1L);when(jdbc.queryForMap(anyString(),anyMap())).thenReturn(Map.of("completedSaleCount",1));}
}
