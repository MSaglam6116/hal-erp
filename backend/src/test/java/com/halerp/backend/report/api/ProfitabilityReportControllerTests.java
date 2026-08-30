package com.halerp.backend.report.api;

import com.halerp.backend.report.api.dto.ReportPageResponse;
import com.halerp.backend.report.application.ProfitabilityReportService;
import com.halerp.backend.report.application.ReportExportLimitException;
import org.junit.jupiter.api.Test;
import java.time.LocalDate;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ProfitabilityReportControllerTests {
 private final ProfitabilityReportService reports=mock(ProfitabilityReportService.class);private final ProfitabilityReportController controller=new ProfitabilityReportController(reports);
 @Test void saleExportForwardsFiltersAndRepresentsIncompleteProfitSafely(){UUID branch=UUID.randomUUID(),customer=UUID.randomUUID(),product=UUID.randomUUID();LocalDate from=LocalDate.of(2026,1,1),to=LocalDate.of(2026,1,31);when(reports.sales(anyMap(),eq(0),eq(100))).thenReturn(new ReportPageResponse(List.of(Map.of("saleNumber","P25B-Ş;\n=SAFE","knownCost","25.00","costComplete",false,"incompleteCostQuantity","5.000")),0,100,1,1,true,true,Map.of()));var response=controller.salesExport(from,to,branch,customer," P25B ",product,false);org.mockito.ArgumentCaptor<Map> captor=org.mockito.ArgumentCaptor.forClass(Map.class);verify(reports).sales(captor.capture(),eq(0),eq(100));assertThat(captor.getValue()).containsEntry("fromDate",from).containsEntry("toDate",to).containsEntry("branchId",branch).containsEntry("customerId",customer).containsEntry("saleNumber","P25B").containsEntry("productId",product).containsEntry("costComplete",false);String csv=new String(response.getBody(),java.nio.charset.StandardCharsets.UTF_8);assertThat(csv).startsWith("\uFEFF").contains("P25B-Ş;\n=SAFE").contains("25.00","Maliyet Eksik").doesNotContain("null");}
 @Test void exportLimitStopsBeforeSubsequentPages(){when(reports.products(anyMap(),eq(0),eq(100))).thenReturn(new ReportPageResponse(List.of(),0,100,10001,101,true,false,Map.of()));assertThatThrownBy(()->controller.productsExport(null,null,null,null,null,null)).isInstanceOf(ReportExportLimitException.class);verify(reports,times(1)).products(anyMap(),anyInt(),anyInt());}
}
