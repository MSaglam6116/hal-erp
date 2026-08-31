package com.halerp.backend.report.application;

import com.halerp.backend.shared.security.AuthenticatedUserPrincipal;
import com.halerp.backend.user.domain.UserRole;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class AdvancedReportPostgresResultTests {
 @Autowired AdvancedReportService reports; @Autowired JdbcTemplate jdbc;
 @AfterEach void clear(){SecurityContextHolder.clearContext();}
 @Test @Transactional void representativeResultsComeFromBusinessAggregatesAndLedgers(){
  List<Scope> scopes=jdbc.query("select o.id,c.id,b.id,u.id from organizations o join companies c on c.organization_id=o.id join branches b on b.company_id=c.id join app_users u on u.organization_id=o.id order by o.id limit 1",(rs,n)->new Scope(rs.getObject(1,UUID.class),rs.getObject(2,UUID.class),rs.getObject(3,UUID.class),rs.getObject(4,UUID.class)));
  Assumptions.assumeFalse(scopes.isEmpty());Scope s=scopes.getFirst();authenticate(s.organization());
  UUID customer=UUID.randomUUID(),producer=UUID.randomUUID(),product=UUID.randomUUID(),sale=UUID.randomUUID(),receipt=UUID.randomUUID(),collection=UUID.randomUUID(),payment=UUID.randomUUID(),customerAccount=UUID.randomUUID(),producerAccount=UUID.randomUUID();String prefix="P25A-"+UUID.randomUUID();
  update("insert into customers(id,organization_id,customer_type,name,created_at,updated_at) values (?,?, 'COMPANY',?,now(),now())",customer,s.organization(),prefix+" CUSTOMER");
  update("insert into producers(id,organization_id,producer_type,name,created_at,updated_at) values (?,?, 'INDIVIDUAL',?,now(),now())",producer,s.organization(),prefix+" PRODUCER");
  update("insert into products(id,organization_id,code,name,search_text,default_unit,created_at,updated_at) values (?,?,?,?,?, 'KG',now(),now())",product,s.organization(),prefix,prefix+" PRODUCT",prefix+" "+prefix+" PRODUCT");
  update("insert into sales(id,organization_id,company_id,branch_id,customer_id,sale_number,sale_date,status,subtotal,charge_total,total_amount,created_at,updated_at) values (?,?,?,?,?,?,current_date,'COMPLETED',100,5,105,now(),now())",sale,s.organization(),s.company(),s.branch(),customer,prefix+"-SALE");
  update("insert into sale_items(id,sale_id,product_id,quantity,unit,unit_price,line_total) values (?,?,?,2,'KG',50,100)",UUID.randomUUID(),sale,product);
  update("insert into goods_receipts(id,organization_id,company_id,branch_id,producer_id,receipt_number,receipt_date,status,purchase_subtotal,charge_total,producer_payable_amount,created_at,updated_at) values (?,?,?,?,?,?,current_date,'COMPLETED',100,10,90,now(),now())",receipt,s.organization(),s.company(),s.branch(),producer,prefix+"-RECEIPT");
  update("insert into goods_receipt_items(id,goods_receipt_id,product_id,quantity,unit,unit_cost) values (?,?,?,4,'KG',25)",UUID.randomUUID(),receipt,product);
  update("insert into customer_collections(id,organization_id,company_id,branch_id,customer_id,amount,collection_date,payment_method,reference_number,status,created_at,updated_at) values (?,?,?,?,?,20,current_date,'CASH',?,'COMPLETED',now(),now())",collection,s.organization(),s.company(),s.branch(),customer,prefix+"-COLLECTION");
  update("insert into producer_payments(id,organization_id,company_id,branch_id,producer_id,amount,payment_date,payment_method,reference_number,status,created_at,updated_at) values (?,?,?,?,?,30,current_date,'BANK_TRANSFER',?,'COMPLETED',now(),now())",payment,s.organization(),s.company(),s.branch(),producer,prefix+"-PAYMENT");
  update("insert into financial_accounts(id,organization_id,party_type,party_id,created_at) values (?,?,'CUSTOMER',?,now()),(?,?,'PRODUCER',?,now())",customerAccount,s.organization(),customer,producerAccount,s.organization(),producer);
  movement(s.organization(),customerAccount,"CUSTOMER_SALE",new BigDecimal("150"),UUID.randomUUID());movement(s.organization(),customerAccount,"CUSTOMER_COLLECTION",new BigDecimal("-20"),UUID.randomUUID());movement(s.organization(),producerAccount,"PRODUCER_PURCHASE",new BigDecimal("80"),UUID.randomUUID());movement(s.organization(),producerAccount,"PRODUCER_PAYMENT",new BigDecimal("-30"),UUID.randomUUID());
  update("insert into customer_risk_profiles(id,organization_id,customer_id,status,reason,valid_from,valid_to,created_by_user_id,updated_by_user_id,created_at,updated_at) values (?,?,?,'WARNING','P2.5A risk',current_date-1,current_date+1,?,?,now(),now())",UUID.randomUUID(),s.organization(),customer,s.user(),s.user());

  var sales=reports.sales(common(s.branch(),"customerId",customer,"number",prefix),0,1);assertPage(sales,1);assertThat(decimal(sales.summary().get("totalAmount"))).isEqualByComparingTo("105");assertThat(sales.content().getFirst()).containsEntry("saleId",sale).containsEntry("itemCount",1L);
  var products=reports.productSales(common(s.branch(),"productId",product,"customerId",customer,"search",prefix),0,1);assertPage(products,1);assertThat(decimal(products.content().getFirst().get("grossQuantitySold"))).isEqualByComparingTo("2");assertThat(decimal(products.content().getFirst().get("lineRevenue"))).isEqualByComparingTo("100");
  var receipts=reports.receipts(common(s.branch(),"producerId",producer,"number",prefix,"productId",product),0,1);assertPage(receipts,1);assertThat(decimal(receipts.summary().get("producerPayableAmount"))).isEqualByComparingTo("90");
  var collections=reports.collections(transaction(s.branch(),customer,prefix),0,1);assertPage(collections,1);assertThat(collections.content().getFirst()).containsEntry("collectionId",collection).containsEntry("treasuryAccountId",null);assertThat(decimal(collections.summary().get("amount"))).isEqualByComparingTo("20");
  var payments=reports.payments(transaction(s.branch(),producer,prefix),0,1);assertPage(payments,1);assertThat(payments.content().getFirst()).containsEntry("paymentId",payment);assertThat(decimal(payments.summary().get("amount"))).isEqualByComparingTo("30");
  var receivables=reports.receivables(true,balance(prefix),0,1);assertPage(receivables,1);assertThat(decimal(receivables.content().getFirst().get("balance"))).isEqualByComparingTo("130");assertThat(decimal(receivables.summary().get("totalBalance"))).isEqualByComparingTo("130");
  var payables=reports.receivables(false,balance(prefix),0,1);assertPage(payables,1);assertThat(decimal(payables.content().getFirst().get("balance"))).isEqualByComparingTo("50");
  var risk=reports.risk(risk(prefix),0,1);assertPage(risk,1);assertThat(risk.content().getFirst()).containsEntry("effectiveStatus","WARNING");assertThat(decimal(risk.content().getFirst().get("receivableBalance"))).isEqualByComparingTo("130");
 }
 private void authenticate(UUID organization){var principal=new AuthenticatedUserPrincipal(UUID.randomUUID(),organization,"report-result-test",Set.of(UserRole.ORG_ADMIN));SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(principal,null,List.of()));}
 private void movement(UUID organization,UUID account,String type,BigDecimal amount,UUID reference){update("insert into financial_movements(id,organization_id,financial_account_id,movement_type,amount,movement_date,reference_type,reference_id,created_at) values (?,?,?,?,?,current_date,'P2_5A_TEST',?,now())",UUID.randomUUID(),organization,account,type,amount,reference);}
 private void update(String sql,Object...args){jdbc.update(sql,args);}
 private static void assertPage(com.halerp.backend.report.api.dto.ReportPageResponse page,long total){assertThat(page.number()).isZero();assertThat(page.size()).isEqualTo(1);assertThat(page.totalElements()).isEqualTo(total);assertThat(page.totalPages()).isEqualTo(1);assertThat(page.first()).isTrue();assertThat(page.last()).isTrue();}
 private static BigDecimal decimal(Object value){return new BigDecimal(String.valueOf(value));}
 private static Map<String,Object> common(UUID branch,Object...entries){Map<String,Object> p=new HashMap<>();for(String key:List.of("fromDate","toDate","branchId","status","customerId","producerId","number","productId","search"))p.put(key,null);p.put("branchId",branch);for(int i=0;i<entries.length;i+=2)p.put(String.valueOf(entries[i]),entries[i+1]);return p;}
 private static Map<String,Object> transaction(UUID branch,UUID party,String search){Map<String,Object> p=common(branch,"search",search);p.put("partyId",party);p.put("paymentMethod",null);p.put("treasuryAccountId",null);return p;}
 private static Map<String,Object> balance(String search){Map<String,Object> p=new HashMap<>();p.put("search",search);p.put("positiveOnly",true);return p;}
 private static Map<String,Object> risk(String search){Map<String,Object> p=balance(search);p.put("positiveOnly",false);p.put("configuredStatus","WARNING");p.put("effectiveStatus","WARNING");return p;}
 private record Scope(UUID organization,UUID company,UUID branch,UUID user){}
}
