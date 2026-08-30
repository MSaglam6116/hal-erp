package com.halerp.backend.report.api;

import com.halerp.backend.report.api.dto.ReportPageResponse;
import com.halerp.backend.report.application.ProfitabilityReportService;
import com.halerp.backend.report.application.ReportExportLimitException;
import com.halerp.backend.report.application.SafeCsvWriter;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.IntFunction;

@RestController
@RequestMapping("/api/reports/profitability")
public class ProfitabilityReportController {
    private static final String POLICY = "hasAnyRole('ORG_ADMIN','MANAGER') and (#branchId == null or @accessControl.branch(#branchId))";
    private final ProfitabilityReportService reports;

    public ProfitabilityReportController(ProfitabilityReportService reports) { this.reports = reports; }

    @GetMapping("/sales") @PreAuthorize(POLICY)
    public ReportPageResponse sales(@RequestParam(required=false) LocalDate from,
                                    @RequestParam(required=false) LocalDate to,
                                    @RequestParam(required=false) UUID branchId,
                                    @RequestParam(required=false) UUID customerId,
                                    @RequestParam(required=false) String saleNumber,
                                    @RequestParam(required=false) UUID productId,
                                    @RequestParam(required=false) Boolean costComplete,
                                    @RequestParam(defaultValue="0") int page,
                                    @RequestParam(defaultValue="25") int size) {
        return reports.sales(parameters(from,to,branchId,customerId,saleNumber,productId,null,costComplete),page,size);
    }

    @GetMapping("/products") @PreAuthorize(POLICY)
    public ReportPageResponse products(@RequestParam(required=false) LocalDate from,
                                       @RequestParam(required=false) LocalDate to,
                                       @RequestParam(required=false) UUID branchId,
                                       @RequestParam(required=false) UUID customerId,
                                       @RequestParam(required=false) UUID productId,
                                       @RequestParam(required=false) String search,
                                       @RequestParam(defaultValue="0") int page,
                                       @RequestParam(defaultValue="25") int size) {
        return reports.products(parameters(from,to,branchId,customerId,null,productId,search,null),page,size);
    }

    @GetMapping("/customers") @PreAuthorize(POLICY)
    public ReportPageResponse customers(@RequestParam(required=false) LocalDate from,
                                        @RequestParam(required=false) LocalDate to,
                                        @RequestParam(required=false) UUID branchId,
                                        @RequestParam(required=false) UUID customerId,
                                        @RequestParam(required=false) String search,
                                        @RequestParam(defaultValue="0") int page,
                                        @RequestParam(defaultValue="25") int size) {
        return reports.customers(parameters(from,to,branchId,customerId,null,null,search,null),page,size);
    }

    @GetMapping(value="/sales/export",produces="text/csv") @PreAuthorize(POLICY)
    public ResponseEntity<byte[]> salesExport(@RequestParam(required=false) LocalDate from,
                                              @RequestParam(required=false) LocalDate to,
                                              @RequestParam(required=false) UUID branchId,
                                              @RequestParam(required=false) UUID customerId,
                                              @RequestParam(required=false) String saleNumber,
                                              @RequestParam(required=false) UUID productId,
                                              @RequestParam(required=false) Boolean costComplete) {
        Map<String,Object> filters=parameters(from,to,branchId,customerId,saleNumber,productId,null,costComplete);
        return csv("satis-karliligi.csv",page->reports.sales(filters,page,100),
                List.of("Satış No","Tarih","Şube","Müşteri","Gelir","Bilinen Maliyet","Maliyet Tam","Eksik Maliyet Miktarı","Brüt Kâr","Marj %"),
                List.of("saleNumber","saleDate","branchCode","customerName","revenue","knownCost","costComplete","incompleteCostQuantity","grossProfit","marginPercent"));
    }

    @GetMapping(value="/products/export",produces="text/csv") @PreAuthorize(POLICY)
    public ResponseEntity<byte[]> productsExport(@RequestParam(required=false) LocalDate from,
                                                 @RequestParam(required=false) LocalDate to,
                                                 @RequestParam(required=false) UUID branchId,
                                                 @RequestParam(required=false) UUID customerId,
                                                 @RequestParam(required=false) UUID productId,
                                                 @RequestParam(required=false) String search) {
        Map<String,Object> filters=parameters(from,to,branchId,customerId,null,productId,search,null);
        return csv("urun-karliligi.csv",page->reports.products(filters,page,100),
                List.of("Ürün Kodu","Ürün","Birim","Satılan Miktar","Satır Geliri","Bilinen Maliyet","Maliyet Tam","Eksik Maliyet Miktarı","Brüt Kâr","Marj %"),
                List.of("productCode","productName","unit","quantitySold","lineRevenue","knownCost","costComplete","incompleteCostQuantity","grossProfit","marginPercent"));
    }

    @GetMapping(value="/customers/export",produces="text/csv") @PreAuthorize(POLICY)
    public ResponseEntity<byte[]> customersExport(@RequestParam(required=false) LocalDate from,
                                                  @RequestParam(required=false) LocalDate to,
                                                  @RequestParam(required=false) UUID branchId,
                                                  @RequestParam(required=false) UUID customerId,
                                                  @RequestParam(required=false) String search) {
        Map<String,Object> filters=parameters(from,to,branchId,customerId,null,null,search,null);
        return csv("musteri-karliligi.csv",page->reports.customers(filters,page,100),
                List.of("Müşteri","Tamamlanan Satış","Gelir","Bilinen Maliyet","Tam Maliyetli Satış","Eksik Maliyetli Satış","Maliyet Tam","Eksik Maliyet Miktarı","Brüt Kâr","Marj %"),
                List.of("customerName","completedSaleCount","revenue","knownCost","completeCostSaleCount","incompleteCostSaleCount","costComplete","incompleteCostQuantity","grossProfit","marginPercent"));
    }

    private static Map<String,Object> parameters(LocalDate from,LocalDate to,UUID branchId,UUID customerId,
                                                  String saleNumber,UUID productId,String search,Boolean costComplete) {
        Map<String,Object> result=new HashMap<>();result.put("fromDate",from);result.put("toDate",to);
        result.put("branchId",branchId);result.put("customerId",customerId);result.put("productId",productId);
        result.put("saleNumber",text(saleNumber));result.put("search",text(search));result.put("costComplete",costComplete);
        return result;
    }

    private static String text(String value){return value==null||value.isBlank()?null:value.trim();}

    private static ResponseEntity<byte[]> csv(String filename,IntFunction<ReportPageResponse> loader,
                                              List<String> headers,List<String> keys) {
        ReportPageResponse first=loader.apply(0);
        if(first.totalElements()>10000)throw new ReportExportLimitException();
        List<Map<String,Object>> rows=new ArrayList<>(csvRows(first.content()));
        for(int page=1;page<first.totalPages();page++)rows.addAll(csvRows(loader.apply(page).content()));
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION,"attachment; filename=\""+filename+"\"")
                .contentType(new MediaType("text","csv",StandardCharsets.UTF_8))
                .body(SafeCsvWriter.write(headers,keys,rows));
    }

    private static List<Map<String,Object>> csvRows(List<Map<String,Object>> source) {
        return source.stream().map(row->{Map<String,Object> copy=new java.util.LinkedHashMap<>(row);
            if(copy.get("costComplete") instanceof Boolean complete)
                copy.put("costComplete",complete?"Maliyet Tam":"Maliyet Eksik");
            return copy;}).toList();
    }
}
