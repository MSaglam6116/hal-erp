package com.halerp.backend.report.api;
import com.halerp.backend.report.api.dto.OperationalReportSummary;
import com.halerp.backend.report.application.OperationalReportService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.UUID;
@RestController @RequestMapping("/api/reports")
public class ReportController {
 private final OperationalReportService service; public ReportController(OperationalReportService service){this.service=service;}
 @GetMapping("/operational-summary") @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER') and @accessControl.branch(#branchId)")
 public OperationalReportSummary summary(@RequestParam UUID branchId,@RequestParam(required=false) LocalDate from,@RequestParam(required=false) LocalDate to){return service.summary(branchId,from,to);}
}
