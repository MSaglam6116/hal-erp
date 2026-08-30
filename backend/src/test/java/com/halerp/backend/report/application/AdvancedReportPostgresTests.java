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
class AdvancedReportPostgresTests {
 @Autowired AdvancedReportService service; @Autowired JdbcTemplate jdbc;
 @AfterEach void clear(){SecurityContextHolder.clearContext();}
 @Test void allNativeReportContractsExecuteWithNullAndTypedFilters(){
  List<UUID> ids=jdbc.query("select id from organizations order by id limit 1",(rs,n)->rs.getObject(1,UUID.class));
  Assumptions.assumeFalse(ids.isEmpty());
  var principal=new AuthenticatedUserPrincipal(UUID.randomUUID(),ids.getFirst(),"report-test",Set.of(UserRole.ORG_ADMIN));
  SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(principal,null,List.of()));
  executeAll(common(),transaction(),balance(),risk());
  UUID id=UUID.randomUUID(); Map<String,Object> common=common();
  common.put("fromDate",LocalDate.of(2020,1,1)); common.put("toDate",LocalDate.of(2030,12,31));
  common.put("branchId",id); common.put("status","COMPLETED"); common.put("customerId",id);
  common.put("producerId",id); common.put("number","TEST"); common.put("productId",id); common.put("search","TEST");
  Map<String,Object> transaction=new HashMap<>(common); transaction.put("partyId",id);
  transaction.put("paymentMethod","CASH"); transaction.put("treasuryAccountId",id);
  Map<String,Object> balance=balance(); balance.put("search","TEST");
  Map<String,Object> risk=risk(); risk.put("search","TEST"); risk.put("configuredStatus","WARNING"); risk.put("effectiveStatus","WARNING");
  executeAll(common,transaction,balance,risk);
 }
 private void executeAll(Map<String,Object> common,Map<String,Object> transaction,Map<String,Object> balance,Map<String,Object> risk){
  assertThatCode(()->service.sales(common,0,1)).doesNotThrowAnyException(); assertThatCode(()->service.productSales(common,0,1)).doesNotThrowAnyException();
  assertThatCode(()->service.customerSales(common,0,1)).doesNotThrowAnyException(); assertThatCode(()->service.receipts(common,0,1)).doesNotThrowAnyException();
  assertThatCode(()->service.producerPurchases(common,0,1)).doesNotThrowAnyException(); assertThatCode(()->service.collections(transaction,0,1)).doesNotThrowAnyException();
  assertThatCode(()->service.payments(transaction,0,1)).doesNotThrowAnyException(); assertThatCode(()->service.receivables(true,balance,0,1)).doesNotThrowAnyException();
  assertThatCode(()->service.receivables(false,balance,0,1)).doesNotThrowAnyException(); assertThatCode(()->service.risk(risk,0,1)).doesNotThrowAnyException();
 }
 private static Map<String,Object> common(){Map<String,Object> p=new HashMap<>();for(String key:List.of("fromDate","toDate","branchId","status","customerId","producerId","number","productId","search"))p.put(key,null);return p;}
 private static Map<String,Object> transaction(){Map<String,Object> p=common();p.put("partyId",null);p.put("paymentMethod",null);p.put("treasuryAccountId",null);return p;}
 private static Map<String,Object> balance(){Map<String,Object> p=new HashMap<>();p.put("search",null);p.put("positiveOnly",true);return p;}
 private static Map<String,Object> risk(){Map<String,Object> p=balance();p.put("positiveOnly",false);p.put("configuredStatus",null);p.put("effectiveStatus",null);return p;}
}
