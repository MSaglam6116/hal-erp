package com.halerp.backend.report.api;

import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;
import java.util.Arrays;
import java.util.List;
import static org.assertj.core.api.Assertions.assertThat;

class ProfitabilityReportAuthorizationTests {
 @Test void everyReportAndExportIsRestrictedToAdministratorsAndManagers(){
  var methods=Arrays.stream(ProfitabilityReportController.class.getDeclaredMethods()).filter(method->method.isAnnotationPresent(PreAuthorize.class)).toList();
  assertThat(methods).hasSize(6).allSatisfy(method->{String policy=method.getAnnotation(PreAuthorize.class).value();assertThat(policy).contains("'ORG_ADMIN'","'MANAGER'","@accessControl.branch");for(String denied:List.of("SALES","RECEIVING","CASHIER"))assertThat(policy).doesNotContain("'"+denied+"'");});
 }
}
