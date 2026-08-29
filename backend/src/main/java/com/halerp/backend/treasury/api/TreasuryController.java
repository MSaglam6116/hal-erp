package com.halerp.backend.treasury.api;
import com.halerp.backend.treasury.api.dto.*; import com.halerp.backend.treasury.application.TreasuryAccountService; import com.halerp.backend.treasury.domain.TreasuryAccountType; import jakarta.validation.Valid; import org.springframework.http.*; import org.springframework.security.access.prepost.PreAuthorize; import org.springframework.web.bind.annotation.*; import java.net.URI; import java.util.*;
@RestController @RequestMapping("/api/treasury/accounts") public class TreasuryController {
 private final TreasuryAccountService service; public TreasuryController(TreasuryAccountService s){service=s;}
 @GetMapping @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','CASHIER')") public List<TreasuryAccountResponse> list(@RequestParam(required=false) UUID branchId,@RequestParam(required=false) TreasuryAccountType accountType,@RequestParam(required=false) Boolean active){return service.list(branchId,accountType,active);}
 @GetMapping("/{id}") @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','CASHIER')") public TreasuryAccountResponse get(@PathVariable UUID id){return service.get(id);}
 @PostMapping @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER')") public ResponseEntity<TreasuryAccountResponse> create(@Valid @RequestBody CreateTreasuryAccountRequest request){var value=service.create(request);return ResponseEntity.created(URI.create("/api/treasury/accounts/"+value.id())).body(value);}
 @PatchMapping("/{id}/active") @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER')") public TreasuryAccountResponse active(@PathVariable UUID id,@RequestBody TreasuryActiveRequest request){return service.active(id,request.active());}
 @PostMapping("/{id}/opening-balance") @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER')") public TreasuryAccountResponse opening(@PathVariable UUID id,@Valid @RequestBody TreasuryOpeningBalanceRequest request){return service.opening(id,request);}
}
