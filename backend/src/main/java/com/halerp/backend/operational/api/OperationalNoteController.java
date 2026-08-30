package com.halerp.backend.operational.api;
import com.halerp.backend.operational.application.OperationalNoteService; import com.halerp.backend.operational.api.dto.*; import com.halerp.backend.operational.domain.OperationalEntityType;
import jakarta.validation.Valid; import org.springframework.http.*; import org.springframework.security.access.prepost.PreAuthorize; import org.springframework.web.bind.annotation.*; import java.util.*;
@RestController @RequestMapping("/api/notes") @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','SALES','RECEIVING','CASHIER')")
public class OperationalNoteController {private final OperationalNoteService service;public OperationalNoteController(OperationalNoteService service){this.service=service;}
 @GetMapping public List<NoteResponse> list(@RequestParam OperationalEntityType entityType,@RequestParam UUID entityId){return service.list(entityType,entityId);}
 @PostMapping public ResponseEntity<NoteResponse> create(@Valid @RequestBody NoteRequest request){return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));}
 @PutMapping("/{id}") public NoteResponse update(@PathVariable UUID id,@Valid @RequestBody NoteRequest request){return service.update(id,request);}
 @PostMapping("/{id}/archive") public NoteResponse archive(@PathVariable UUID id){return service.archive(id);}
}
