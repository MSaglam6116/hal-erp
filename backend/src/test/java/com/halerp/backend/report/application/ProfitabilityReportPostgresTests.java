package com.halerp.backend.report.application;

import com.halerp.backend.shared.security.AuthenticatedUserPrincipal;
import com.halerp.backend.user.domain.UserRole;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import java.time.LocalDate;
import java.util.*;
import static org.assertj.core.api.Assertions.assertThatCode;

@SpringBootTest
class ProfitabilityReportPostgresTests {
 @Autowired ProfitabilityReportService reports; @Autowired JdbcTemplate jdbc;
 @AfterEach void clear(){SecurityContextHolder.clearContext();}
 @Test void allProfitabilityQueriesExecuteWithNullAndTypedFilters(){
  List<UUID> organizations=jdbc.query("select distinct o.id from organizations o join companies c on c.organization_id=o.id join branches b on b.company_id=c.id order by o.id limit 1",(rs,n)->rs.getObject(1,UUID.class));Assumptions.assumeFalse(organizations.isEmpty());authenticate(organizations.getFirst());
  assertThatCode(()->execute(parameters())).doesNotThrowAnyException();
  Map<String,Object> typed=parameters();UUID id=UUID.randomUUID();UUID branch=jdbc.queryForObject("select b.id from branches b join companies c on c.id=b.company_id where c.organization_id=? order by b.id limit 1",UUID.class,organizations.getFirst());typed.put("fromDate",LocalDate.of(2020,1,1));typed.put("toDate",LocalDate.of(2030,1,1));typed.put("branchId",branch);typed.put("customerId",id);typed.put("productId",id);typed.put("saleNumber","P25B");typed.put("search","P25B");typed.put("costComplete",true);
  assertThatCode(()->execute(typed)).doesNotThrowAnyException();
 }
 private void execute(Map<String,Object> p){reports.sales(p,0,1);reports.products(p,0,1);reports.customers(p,0,1);}
 private void authenticate(UUID organization){var principal=new AuthenticatedUserPrincipal(UUID.randomUUID(),organization,"profit-test",Set.of(UserRole.ORG_ADMIN));SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(principal,null,List.of()));}
 static Map<String,Object> parameters(){Map<String,Object> p=new HashMap<>();for(String key:List.of("fromDate","toDate","branchId","customerId","saleNumber","productId","search","costComplete"))p.put(key,null);return p;}
}
