package com.halerp.backend.report.application;

import com.halerp.backend.report.api.dto.ReportPageResponse;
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
import java.util.*;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest
class ProfitabilityReportPostgresResultTests {
 @Autowired ProfitabilityReportService reports; @Autowired JdbcTemplate jdbc;
 private Scope scope;private UUID producer;private String prefix;
 @AfterEach void clear(){SecurityContextHolder.clearContext();}

 @Test @Transactional void authoritativeCostsTransfersUnknownsCancellationAndChargesAreTruthful(){
  setup();
  Scenario receipt=scenario("RECEIPT",new BigDecimal("600"),new BigDecimal("600"),"COMPLETED",List.of(new LotUse(receiptLot(product("R-P"),new BigDecimal("100"),new BigDecimal("10")),new BigDecimal("30"))));
  assertSale(receipt,new BigDecimal("300"),true,BigDecimal.ZERO,new BigDecimal("300"),new BigDecimal("50"));
  assertThat(decimal(sales(receipt).summary().get("grossProfit"))).isEqualByComparingTo("300");

  UUID multiProduct=product("M-P");UUID lotA=receiptLot(multiProduct,new BigDecimal("10"),new BigDecimal("8"));UUID lotB=receiptLot(multiProduct,new BigDecimal("20"),new BigDecimal("12"));
  Scenario multi=scenario("MULTI",new BigDecimal("400"),new BigDecimal("400"),"COMPLETED",List.of(new LotUse(lotA,new BigDecimal("10")),new LotUse(lotB,new BigDecimal("10"))));
  assertSale(multi,new BigDecimal("200"),true,BigDecimal.ZERO,new BigDecimal("200"),new BigDecimal("50"));

  UUID transferProduct=product("T-P");UUID origin=receiptLot(transferProduct,new BigDecimal("20"),new BigDecimal("10"));UUID hopOne=transferLot(origin,transferProduct,scope.branch(),scope.branchB(),new BigDecimal("10"),"T1");UUID hopTwo=transferLot(hopOne,transferProduct,scope.branchB(),scope.branchC(),new BigDecimal("10"),"T2");
  Scenario transfer=scenario("TRANSFER",new BigDecimal("100"),new BigDecimal("100"),"COMPLETED",scope.branchC(),List.of(new LotUse(hopTwo,new BigDecimal("5"))));
  assertSale(transfer,new BigDecimal("50"),true,BigDecimal.ZERO,new BigDecimal("50"),new BigDecimal("50"));

  UUID adjustmentProduct=product("A-P");Scenario adjustment=scenario("ADJUST",new BigDecimal("100"),new BigDecimal("100"),"COMPLETED",List.of(new LotUse(adjustmentLot(adjustmentProduct,new BigDecimal("5")),new BigDecimal("5"))));
  assertSale(adjustment,BigDecimal.ZERO,false,new BigDecimal("5"),null,null);

  UUID mixedProduct=product("X-P");UUID known=receiptLot(mixedProduct,new BigDecimal("5"),new BigDecimal("10"));UUID unknown=adjustmentLot(mixedProduct,new BigDecimal("5"));Scenario mixed=scenario("MIXED",new BigDecimal("200"),new BigDecimal("200"),"COMPLETED",List.of(new LotUse(known,new BigDecimal("5")),new LotUse(unknown,new BigDecimal("5"))));
  assertSale(mixed,new BigDecimal("50"),false,new BigDecimal("5"),null,null);

  UUID corruptProduct=product("CORRUPT-P"),corruptOrigin=receiptLot(corruptProduct,new BigDecimal("10"),new BigDecimal("9"));UUID cycleA=transferLot(corruptOrigin,corruptProduct,scope.branch(),scope.branchB(),new BigDecimal("5"),"CY-A"),cycleB=transferLot(cycleA,corruptProduct,scope.branchB(),scope.branchC(),new BigDecimal("5"),"CY-B");update("update lots set source_lot_id=? where id=?",cycleB,cycleA);Scenario corrupt=scenario("CORRUPT",new BigDecimal("100"),new BigDecimal("100"),"COMPLETED",scope.branchB(),List.of(new LotUse(cycleA,new BigDecimal("5"))));assertSale(corrupt,BigDecimal.ZERO,false,new BigDecimal("5"),null,null);

  UUID cancelledProduct=product("C-P");Scenario cancelled=scenario("CANCELLED",new BigDecimal("100"),new BigDecimal("100"),"CANCELLED",List.of(new LotUse(receiptLot(cancelledProduct,new BigDecimal("10"),new BigDecimal("5")),new BigDecimal("10"))));
  assertThat(sales(cancelled).totalElements()).isZero();

  UUID chargeProduct=product("CH-P");Scenario charged=scenario("CHARGE",new BigDecimal("100"),new BigDecimal("120"),"COMPLETED",List.of(new LotUse(receiptLot(chargeProduct,new BigDecimal("10"),new BigDecimal("5")),new BigDecimal("10"))));
  assertSale(charged,new BigDecimal("50"),true,BigDecimal.ZERO,new BigDecimal("70"),new BigDecimal("58.33"));
  Map<String,Object> productRow=products(charged).content().getFirst();assertThat(decimal(productRow.get("lineRevenue"))).isEqualByComparingTo("100");assertThat(decimal(productRow.get("grossProfit"))).isEqualByComparingTo("50");
  Map<String,Object> customerRow=customers(charged).content().getFirst();assertThat(decimal(customerRow.get("revenue"))).isEqualByComparingTo("120");assertThat(decimal(customerRow.get("grossProfit"))).isEqualByComparingTo("70");

  ReportPageResponse first=reports.sales(filter(receipt),0,1),bounded=reports.sales(filter(receipt),0,1000);assertThat(first.totalElements()).isEqualTo(1);assertThat(first.totalPages()).isEqualTo(1);assertThat(first.summary()).isEqualTo(bounded.summary());assertThat(bounded.size()).isEqualTo(100);
 }

 private void setup(){List<Scope> scopes=jdbc.query("select o.id,c.id,b.id,u.id from organizations o join companies c on c.organization_id=o.id join branches b on b.company_id=c.id join app_users u on u.organization_id=o.id order by o.id limit 1",(rs,n)->new Scope(rs.getObject(1,UUID.class),rs.getObject(2,UUID.class),rs.getObject(3,UUID.class),null,null,rs.getObject(4,UUID.class)));Assumptions.assumeFalse(scopes.isEmpty());Scope base=scopes.getFirst();prefix="P25B-"+UUID.randomUUID();scope=base;UUID branchB=branch("B"),branchC=branch("C");scope=new Scope(base.organization(),base.company(),base.branch(),branchB,branchC,base.user());producer=UUID.randomUUID();update("insert into producers(id,organization_id,producer_type,name,created_at,updated_at) values (?,?, 'INDIVIDUAL',?,now(),now())",producer,scope.organization(),prefix+" PRODUCER");var principal=new AuthenticatedUserPrincipal(UUID.randomUUID(),scope.organization(),"profit-result-test",Set.of(UserRole.ORG_ADMIN));SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(principal,null,List.of()));}
 private UUID branch(String suffix){UUID id=UUID.randomUUID();update("insert into branches(id,company_id,name,code,city,created_at,updated_at) values (?,?,?,?, 'İstanbul',now(),now())",id,scope==null?existingCompany():scope.company(),prefix==null?"P25B "+suffix:prefix+" "+suffix,"P25B"+UUID.randomUUID().toString().substring(0,8));return id;}
 private UUID existingCompany(){return jdbc.queryForObject("select c.id from companies c join branches b on b.company_id=c.id join app_users u on u.organization_id=c.organization_id order by c.id limit 1",UUID.class);}
 private UUID product(String suffix){UUID id=UUID.randomUUID();update("insert into products(id,organization_id,code,name,default_unit,created_at,updated_at) values (?,?,?,?, 'KG',now(),now())",id,scope.organization(),prefix+suffix,prefix+" "+suffix);return id;}
 private UUID customer(String suffix){UUID id=UUID.randomUUID();update("insert into customers(id,organization_id,customer_type,name,created_at,updated_at) values (?,?, 'COMPANY',?,now(),now())",id,scope.organization(),prefix+" "+suffix);return id;}
 private UUID receiptLot(UUID product,BigDecimal quantity,BigDecimal unitCost){UUID receipt=UUID.randomUUID(),item=UUID.randomUUID(),lot=UUID.randomUUID();update("insert into goods_receipts(id,organization_id,company_id,branch_id,producer_id,receipt_number,receipt_date,status,purchase_subtotal,charge_total,producer_payable_amount,created_at,updated_at) values (?,?,?,?,?,?,current_date,'COMPLETED',?,0,?,now(),now())",receipt,scope.organization(),scope.company(),scope.branch(),producer,prefix+receipt,quantity.multiply(unitCost),quantity.multiply(unitCost));update("insert into goods_receipt_items(id,goods_receipt_id,product_id,quantity,unit,unit_cost) values (?,?,?,?,'KG',?)",item,receipt,product,quantity,unitCost);update("insert into lots(id,organization_id,company_id,branch_id,producer_id,product_id,goods_receipt_id,goods_receipt_item_id,origin_type,lot_number,received_quantity,unit,received_at,active) values (?,?,?,?,?,?,?,?,'GOODS_RECEIPT',?,?,'KG',now(),true)",lot,scope.organization(),scope.company(),scope.branch(),producer,product,receipt,item,prefix+lot,quantity);return lot;}
 private UUID adjustmentLot(UUID product,BigDecimal quantity){UUID adjustment=UUID.randomUUID(),lot=UUID.randomUUID();update("insert into stock_adjustments(id,organization_id,company_id,branch_id,product_id,adjustment_type,quantity,unit,reason,status,created_by_user_id,created_at) values (?,?,?,?,?,'ADJUSTMENT_IN',?,'KG','P25B','ACTIVE',?,now())",adjustment,scope.organization(),scope.company(),scope.branch(),product,quantity,scope.user());update("insert into lots(id,organization_id,company_id,branch_id,product_id,origin_type,stock_adjustment_id,lot_number,received_quantity,unit,received_at,active) values (?,?,?,?,?,'STOCK_ADJUSTMENT',?,?,?,'KG',now(),true)",lot,scope.organization(),scope.company(),scope.branch(),product,adjustment,prefix+lot,quantity);return lot;}
 private UUID transferLot(UUID sourceLot,UUID product,UUID sourceBranch,UUID destinationBranch,BigDecimal quantity,String suffix){UUID transfer=UUID.randomUUID(),item=UUID.randomUUID(),destination=UUID.randomUUID();update("insert into stock_transfers(id,organization_id,source_branch_id,destination_branch_id,transfer_number,transfer_date,status,created_by_user_id,created_at,updated_at) values (?,?,?,?,?,current_date,'COMPLETED',?,now(),now())",transfer,scope.organization(),sourceBranch,destinationBranch,prefix+suffix,scope.user());update("insert into stock_transfer_items(id,transfer_id,product_id,quantity,unit,created_at) values (?,?,?,?, 'KG',now())",item,transfer,product,quantity);update("insert into lots(id,organization_id,company_id,branch_id,product_id,origin_type,stock_transfer_id,source_lot_id,lot_number,received_quantity,unit,received_at,active) values (?,?,?,?,?,'STOCK_TRANSFER',?,?,?,?, 'KG',now(),true)",destination,scope.organization(),scope.company(),destinationBranch,product,transfer,sourceLot,prefix+destination,quantity);update("insert into stock_transfer_allocations(id,transfer_item_id,source_lot_id,destination_lot_id,quantity,created_at) values (?,?,?,?,?,now())",UUID.randomUUID(),item,sourceLot,destination,quantity);return destination;}
 private Scenario scenario(String suffix,BigDecimal lineRevenue,BigDecimal totalRevenue,String status,List<LotUse> lots){return scenario(suffix,lineRevenue,totalRevenue,status,scope.branch(),lots);}
 private Scenario scenario(String suffix,BigDecimal lineRevenue,BigDecimal totalRevenue,String status,UUID branch,List<LotUse> lots){UUID sale=UUID.randomUUID(),item=UUID.randomUUID(),customer=customer(suffix);UUID product=jdbc.queryForObject("select product_id from lots where id=?",UUID.class,lots.getFirst().lot());BigDecimal quantity=lots.stream().map(LotUse::quantity).reduce(BigDecimal.ZERO,BigDecimal::add);update("insert into sales(id,organization_id,company_id,branch_id,customer_id,sale_number,sale_date,status,subtotal,charge_total,total_amount,created_at,updated_at) values (?,?,?,?,?,?,current_date,?,?,?,?,now(),now())",sale,scope.organization(),scope.company(),branch,customer,prefix+suffix,status,lineRevenue,totalRevenue.subtract(lineRevenue),totalRevenue);update("insert into sale_items(id,sale_id,product_id,quantity,unit,unit_price,line_total) values (?,?,?,?,'KG',?,?)",item,sale,product,quantity,lineRevenue.divide(quantity),lineRevenue);for(LotUse use:lots)update("insert into sale_item_lot_allocations(id,sale_item_id,lot_id,quantity,created_at) values (?,?,?,?,now())",UUID.randomUUID(),item,use.lot(),use.quantity());return new Scenario(sale,customer,product,prefix+suffix);}
 private void assertSale(Scenario scenario,BigDecimal known,boolean complete,BigDecimal incomplete,BigDecimal profit,BigDecimal margin){ReportPageResponse page=sales(scenario);assertThat(page.totalElements()).isEqualTo(1);Map<String,Object> row=page.content().getFirst();assertThat(decimal(row.get("knownCost"))).isEqualByComparingTo(known);assertThat(row.get("costComplete")).isEqualTo(complete);assertThat(decimal(row.get("incompleteCostQuantity"))).isEqualByComparingTo(incomplete);if(profit==null)assertThat(row.get("grossProfit")).isNull();else assertThat(decimal(row.get("grossProfit"))).isEqualByComparingTo(profit);if(margin==null)assertThat(row.get("marginPercent")).isNull();else assertThat(decimal(row.get("marginPercent"))).isEqualByComparingTo(margin);}
 private ReportPageResponse sales(Scenario scenario){return reports.sales(filter(scenario),0,25);}private ReportPageResponse products(Scenario scenario){Map<String,Object> p=filter(scenario);p.put("saleNumber",null);p.put("customerId",scenario.customer());return reports.products(p,0,25);}private ReportPageResponse customers(Scenario scenario){Map<String,Object> p=filter(scenario);p.put("saleNumber",null);return reports.customers(p,0,25);}
 private Map<String,Object> filter(Scenario scenario){Map<String,Object> p=ProfitabilityReportPostgresTests.parameters();p.put("saleNumber",scenario.number());p.put("branchId",null);p.put("customerId",scenario.customer());p.put("productId",scenario.product());return p;}
 private void update(String sql,Object...args){jdbc.update(sql,args);}private static BigDecimal decimal(Object value){return new BigDecimal(String.valueOf(value));}
 private record Scope(UUID organization,UUID company,UUID branch,UUID branchB,UUID branchC,UUID user){}private record LotUse(UUID lot,BigDecimal quantity){}private record Scenario(UUID sale,UUID customer,UUID product,String number){}
}
