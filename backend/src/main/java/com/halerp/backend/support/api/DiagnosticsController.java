package com.halerp.backend.support.api;
import com.halerp.backend.organization.application.BranchNotFoundException;
import com.halerp.backend.organization.persistence.BranchRepository;
import com.halerp.backend.shared.security.CurrentUser;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.time.Instant;
import java.util.Arrays;
import java.util.UUID;
@RestController @RequestMapping("/api/diagnostics")
public class DiagnosticsController{
 private final CurrentUser current;private final BranchRepository branches;private final JdbcTemplate jdbc;private final Environment environment;private final String version;
 public DiagnosticsController(CurrentUser current,BranchRepository branches,JdbcTemplate jdbc,Environment environment,@Value("${halerp.application.version:development}")String version){this.current=current;this.branches=branches;this.jdbc=jdbc;this.environment=environment;this.version=version;}
 @GetMapping @PreAuthorize("isAuthenticated() and (#branchId == null or @accessControl.branch(#branchId))")
 public DiagnosticsResponse get(@RequestParam(required=false)UUID branchId){String branch=null;if(branchId!=null){var b=branches.findById(branchId).orElseThrow(()->new BranchNotFoundException(branchId));branch=b.getCode()+" · "+b.getName();}String schemaVersion=jdbc.queryForObject("select version from flyway_schema_history where success = true order by installed_rank desc limit 1",String.class);String[] profiles=environment.getActiveProfiles();String profile=profiles.length==0?"default":String.join(",",Arrays.asList(profiles));return new DiagnosticsResponse(true,version,current.organizationId(),branch,"UP",schemaVersion,profile,Instant.now(),System.getProperty("java.version"));}
 public record DiagnosticsResponse(boolean reachable,String backendVersion,UUID organizationId,String branch,String databaseStatus,String schemaVersion,String environment,Instant serverTime,String javaVersion){}
}
