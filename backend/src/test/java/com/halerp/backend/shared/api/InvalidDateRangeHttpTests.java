package com.halerp.backend.shared.api;

import com.halerp.backend.financial.api.FinancialController;
import com.halerp.backend.financial.application.FinancialQueryService;
import com.halerp.backend.financial.application.FinancialTransactionService;
import com.halerp.backend.receiving.api.GoodsReceiptController;
import com.halerp.backend.receiving.application.GoodsReceiptService;
import com.halerp.backend.report.api.ReportController;
import com.halerp.backend.report.application.AdvancedReportService;
import com.halerp.backend.report.application.OperationalReportService;
import com.halerp.backend.sale.api.SaleController;
import com.halerp.backend.sale.application.SaleService;
import com.halerp.backend.shared.application.InvalidDateRangeException;
import com.halerp.backend.shared.application.CreateSubmissionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.standaloneSetup;

class InvalidDateRangeHttpTests {
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        SaleService sales = mock(SaleService.class);
        GoodsReceiptService receipts = mock(GoodsReceiptService.class);
        FinancialQueryService financial = mock(FinancialQueryService.class);
        OperationalReportService operational = mock(OperationalReportService.class);

        doThrow(new InvalidDateRangeException()).when(sales)
                .search(any(), any(), any(), any(), any(), any(), anyInt(), anyInt());
        doThrow(new InvalidDateRangeException()).when(receipts)
                .search(any(), any(), any(), any(), any(), any(), anyInt(), anyInt());
        doThrow(new InvalidDateRangeException()).when(financial)
                .customerStatement(any(), any(), any(), any(), anyInt(), anyInt());
        doThrow(new InvalidDateRangeException()).when(operational).summary(any(), any(), any());

        mvc = standaloneSetup(
                new SaleController(sales, mock(CreateSubmissionService.class)),
                new GoodsReceiptController(receipts, mock(CreateSubmissionService.class)),
                new FinancialController(mock(FinancialTransactionService.class), financial, mock(CreateSubmissionService.class)),
                new ReportController(operational, mock(AdvancedReportService.class)))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void affectedPublicEndpointsMapInvalidDateRangesToBadRequest() throws Exception {
        UUID id = UUID.randomUUID();
        assertBadRequest("/api/branches/" + id + "/sales/search");
        assertBadRequest("/api/branches/" + id + "/goods-receipts/search");
        assertBadRequest("/api/customers/" + id + "/statement");
        assertBadRequest("/api/reports/operational-summary?branchId=" + id);
    }

    private void assertBadRequest(String path) throws Exception {
        String separator = path.contains("?") ? "&" : "?";
        mvc.perform(get(path + separator + "from=2026-09-02&to=2026-09-01"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value("Başlangıç tarihi bitiş tarihinden sonra olamaz."));
    }
}
