package com.halerp.backend.support.api;
import com.halerp.backend.BackendApplication;
import com.halerp.backend.organization.application.BranchNotFoundException;
import com.halerp.backend.organization.persistence.BranchRepository;
import com.halerp.backend.shared.security.CurrentUser;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.UUID;
@RestController @RequestMapping("/api/diagnostics")
public class DiagnosticsController{
 private final CurrentUser current;private final BranchRepository branches;
 public DiagnosticsController(CurrentUser current,BranchRepository branches){this.current=current;this.branches=branches;}
 @GetMapping @PreAuthorize("isAuthenticated() and (#branchId == null or @accessControl.branch(#branchId))")
 public DiagnosticsResponse get(@RequestParam(required=false)UUID branchId){String branch=null;if(branchId!=null){var b=branches.findById(branchId).orElseThrow(()->new BranchNotFoundException(branchId));branch=b.getCode()+" · "+b.getName();}String version=BackendApplication.class.getPackage().getImplementationVersion();return new DiagnosticsResponse(true,version==null?"development":version,current.organizationId(),branch);}
 public record DiagnosticsResponse(boolean reachable,String backendVersion,UUID organizationId,String branch){}
}
