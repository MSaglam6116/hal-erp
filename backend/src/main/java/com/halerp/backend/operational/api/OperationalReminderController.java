package com.halerp.backend.operational.api;
import com.halerp.backend.operational.application.OperationalReminderService; import com.halerp.backend.operational.api.dto.*; import com.halerp.backend.operational.domain.*;
import jakarta.validation.Valid; import org.springframework.format.annotation.DateTimeFormat; import org.springframework.http.*; import org.springframework.security.access.prepost.PreAuthorize; import org.springframework.web.bind.annotation.*; import java.time.Instant; import java.util.UUID;
import java.util.List;
@RestController @RequestMapping("/api/reminders") @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','SALES','RECEIVING','CASHIER')")
public class OperationalReminderController {private final OperationalReminderService service;public OperationalReminderController(OperationalReminderService service){this.service=service;}
 @GetMapping public ReminderPageResponse list(@RequestParam(required=false)Boolean assignedToMe,@RequestParam(required=false)ReminderStatus status,@RequestParam(required=false)@DateTimeFormat(iso=DateTimeFormat.ISO.DATE_TIME)Instant dueFrom,@RequestParam(required=false)@DateTimeFormat(iso=DateTimeFormat.ISO.DATE_TIME)Instant dueTo,@RequestParam(required=false)Boolean overdue,@RequestParam(required=false)ReminderPriority priority,@RequestParam(required=false)OperationalEntityType entityType,@RequestParam(required=false)UUID entityId,@RequestParam(required=false)UUID branchId,@RequestParam(required=false)String search,@RequestParam(defaultValue="0")int page,@RequestParam(defaultValue="25")int size){return service.list(assignedToMe,status,dueFrom,dueTo,overdue,priority,entityType,entityId,branchId,search,page,size);}
 @GetMapping("/summary") public ReminderSummaryResponse summary(){return service.summary();}
 @GetMapping("/assignees") public List<ReminderAssigneeResponse> assignees(){return service.assignees();}
 @GetMapping("/{id}") public ReminderResponse get(@PathVariable UUID id){return service.get(id);}
 @PostMapping public ResponseEntity<ReminderResponse> create(@Valid @RequestBody ReminderRequest request){return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));}
 @PutMapping("/{id}") public ReminderResponse update(@PathVariable UUID id,@Valid @RequestBody ReminderRequest request){return service.update(id,request);}
 @PostMapping("/{id}/complete") public ReminderResponse complete(@PathVariable UUID id){return service.complete(id);}
 @PostMapping("/{id}/cancel") public ReminderResponse cancel(@PathVariable UUID id){return service.cancel(id);}
}
