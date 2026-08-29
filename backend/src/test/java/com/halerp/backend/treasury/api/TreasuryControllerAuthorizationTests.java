package com.halerp.backend.treasury.api;
import org.junit.jupiter.api.Test; import org.springframework.security.access.prepost.PreAuthorize; import java.util.Arrays; import static org.assertj.core.api.Assertions.assertThat;
class TreasuryControllerAuthorizationTests {
 @Test void readsAreConservativeAndMutationsAreAdministrative() {var methods=Arrays.stream(TreasuryController.class.getDeclaredMethods()).filter(m->m.isAnnotationPresent(PreAuthorize.class)).toList();assertThat(methods).hasSize(5);methods.forEach(m->{String p=m.getAnnotation(PreAuthorize.class).value();if(m.getName().equals("get")||m.getName().equals("list"))assertThat(p).contains("CASHIER").doesNotContain("SALES","RECEIVING");else assertThat(p).contains("ORG_ADMIN","MANAGER").doesNotContain("CASHIER","SALES","RECEIVING");}); }
}
