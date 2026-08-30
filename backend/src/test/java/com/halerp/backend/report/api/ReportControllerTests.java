package com.halerp.backend.report.api;

import com.halerp.backend.report.api.dto.ReportPageResponse;
import com.halerp.backend.report.application.*;
import com.halerp.backend.sale.domain.SaleStatus;
import org.junit.jupiter.api.Test;
import java.time.LocalDate;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ReportControllerTests {
 private final AdvancedReportService reports=mock(AdvancedReportService.class);
 private final ReportController controller=new ReportController(mock(OperationalReportService.class),reports);
 @Test void salesExportForwardsExactActiveFiltersAndProducesSafeCsv(){
  UUID branch=UUID.randomUUID(),customer=UUID.randomUUID(),product=UUID.randomUUID();LocalDate from=LocalDate.of(2026,1,1),to=LocalDate.of(2026,1,31);
  when(reports.sales(anyMap(),eq(0),eq(100))).thenReturn(new ReportPageResponse(List.of(Map.of("saleNumber","  =FORMÜL","customerName","Çağrı; \"Market\"\nŞube")),0,100,1,1,true,true,Map.of()));
  var response=controller.salesExport(from,to,branch,SaleStatus.COMPLETED,customer," S-1 ",product);
  org.mockito.ArgumentCaptor<Map> parameters=org.mockito.ArgumentCaptor.forClass(Map.class);verify(reports).sales(parameters.capture(),eq(0),eq(100));
  assertThat(parameters.getValue()).containsEntry("fromDate",from).containsEntry("toDate",to).containsEntry("branchId",branch).containsEntry("status","COMPLETED").containsEntry("customerId",customer).containsEntry("number","S-1").containsEntry("productId",product);
  assertThat(new String(response.getBody(),java.nio.charset.StandardCharsets.UTF_8)).startsWith("\uFEFF").contains("'  =FORMÜL","Çağrı; \"\"Market\"\"");
 }
 @Test void exportRejectsMoreThanTenThousandRowsBeforeFetchingFurtherPages(){
  when(reports.sales(anyMap(),eq(0),eq(100))).thenReturn(new ReportPageResponse(List.of(),0,100,10001,101,true,false,Map.of()));
  assertThatThrownBy(()->controller.salesExport(null,null,null,null,null,null,null)).isInstanceOf(ReportExportLimitException.class).hasMessage("Rapor dışa aktarım sınırını aşıyor. Filtreleri daraltın.");
  verify(reports,times(1)).sales(anyMap(),anyInt(),anyInt());
 }
}
