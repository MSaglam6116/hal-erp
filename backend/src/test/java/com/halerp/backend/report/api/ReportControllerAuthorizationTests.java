package com.halerp.backend.report.api;

import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;
import java.lang.reflect.Method;
import java.util.*;
import static org.assertj.core.api.Assertions.assertThat;

class ReportControllerAuthorizationTests {
 @Test void everyReportAndExportUsesTheExpectedRoleMatrixAndMatchingPolicy(){
  assertPair("sales","salesExport","ORG_ADMIN","MANAGER","SALES");
  assertPair("productSales","productSalesExport","ORG_ADMIN","MANAGER","SALES");
  assertPair("customerSales","customerSalesExport","ORG_ADMIN","MANAGER","SALES");
  assertPair("receipts","receiptExport","ORG_ADMIN","MANAGER","RECEIVING");
  assertPair("producerPurchases","producerPurchasesExport","ORG_ADMIN","MANAGER","RECEIVING");
  assertPair("collections","collectionsExport","ORG_ADMIN","MANAGER","CASHIER");
  assertPair("payments","paymentsExport","ORG_ADMIN","MANAGER","CASHIER");
  assertPair("receivables","receivablesExport","ORG_ADMIN","MANAGER","SALES","CASHIER");
  assertPair("payables","payablesExport","ORG_ADMIN","MANAGER","CASHIER");
  assertPair("risk","riskExport","ORG_ADMIN","MANAGER","SALES","CASHIER");
 }
 private static void assertPair(String report,String export,String...allowed){
  String reportPolicy=policy(report),exportPolicy=policy(export);
  for(String role:List.of("ORG_ADMIN","MANAGER","SALES","RECEIVING","CASHIER")){
   assertThat(reportPolicy.contains("'"+role+"'")).as("%s access for %s",report,role).isEqualTo(Arrays.asList(allowed).contains(role));
   assertThat(exportPolicy.contains("'"+role+"'")).as("%s export access for %s",report,role).isEqualTo(Arrays.asList(allowed).contains(role));
  }
  assertThat(exportPolicy).isEqualTo(reportPolicy);
 }
 private static String policy(String name){Method method=Arrays.stream(ReportController.class.getDeclaredMethods()).filter(candidate->candidate.getName().equals(name)).findFirst().orElseThrow();return method.getAnnotation(PreAuthorize.class).value();}
}
