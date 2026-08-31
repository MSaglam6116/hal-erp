package com.halerp.backend.onboarding.api;

import com.halerp.backend.onboarding.api.dto.*;
import com.halerp.backend.onboarding.application.*;
import com.halerp.backend.onboarding.domain.ImportType;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin/imports")
@PreAuthorize("hasRole('ORG_ADMIN')")
public class ImportController {
    private final ImportBatchService service; private final ImportCoordinator coordinator;private final OnboardingReconciliationService reconciliation;
    public ImportController(ImportBatchService service,ImportCoordinator coordinator,OnboardingReconciliationService reconciliation){this.service=service;this.coordinator=coordinator;this.reconciliation=reconciliation;}

    @PostMapping(consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ImportBatchResponse> upload(@RequestParam ImportType type,
            @RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate adoptionDate,
            @RequestPart("file") MultipartFile file){
        ImportBatchResponse response=service.upload(type,adoptionDate,file);
        return ResponseEntity.created(URI.create("/api/admin/imports/"+response.id())).body(response);
    }
    @GetMapping public ImportPageResponse<ImportBatchResponse> list(@RequestParam(defaultValue="0")int page,@RequestParam(defaultValue="20")int size){return service.list(page,size);}
    @GetMapping("/{id}") public ImportBatchResponse get(@PathVariable UUID id){return service.get(id);}
    @GetMapping("/{id}/rows") public ImportPageResponse<ImportRowResponse> rows(@PathVariable UUID id,@RequestParam(defaultValue="0")int page,@RequestParam(defaultValue="50")int size){return service.rows(id,page,size);}
    @PutMapping("/{batchId}/rows/{rowId}/decision") public ImportBatchResponse decide(@PathVariable UUID batchId,@PathVariable UUID rowId,@Valid @RequestBody ImportDecisionRequest request){return service.decide(batchId,rowId,request.decision());}
    @PostMapping("/{id}/confirm") public ImportBatchResponse confirm(@PathVariable UUID id){return coordinator.confirm(id);}
    @PostMapping("/{id}/cancel") public ImportBatchResponse cancel(@PathVariable UUID id){return service.cancel(id);}
    @GetMapping("/reconciliation") public OnboardingReconciliationResponse reconciliation(){return reconciliation.get();}

    @GetMapping("/templates/{type}")
    public ResponseEntity<byte[]> template(@PathVariable ImportType type){
        byte[] body=(headers(type)+"\r\n").getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok().contentType(new MediaType("text","csv",StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION,"attachment; filename=hal-erp-"+type.name().toLowerCase()+".csv").body(body);
    }
    private static String headers(ImportType type){return switch(type){
        case CUSTOMER,PRODUCER->"type;name;national_id;tax_number;tax_office;phone;email;city;district;address";
        case PRODUCT->"code;name;category;variety;grade;unit";
        case CUSTOMER_OPENING_BALANCE,PRODUCER_OPENING_BALANCE->"national_id;tax_number;amount;reason";
        case OPENING_INVENTORY->"branch_code;product_code;quantity;unit;unit_cost;reason";
    };}
}
