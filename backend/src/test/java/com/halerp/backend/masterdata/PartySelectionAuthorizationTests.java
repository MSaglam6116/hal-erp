package com.halerp.backend.masterdata;

import com.halerp.backend.customer.api.CustomerController;
import com.halerp.backend.producer.api.ProducerController;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

class PartySelectionAuthorizationTests {
    @Test
    void customerLookupKeepsExistingCustomerReadRolesAndOrganizationBoundary() {
        String policy = policy(CustomerController.class);
        assertThat(policy).contains("ORG_ADMIN", "MANAGER", "SALES", "CASHIER", "@accessControl.organization");
        assertThat(policy).doesNotContain("RECEIVING");
    }

    @Test
    void producerLookupKeepsExistingProducerReadRolesAndOrganizationBoundary() {
        String policy = policy(ProducerController.class);
        assertThat(policy).contains("ORG_ADMIN", "MANAGER", "RECEIVING", "CASHIER", "@accessControl.organization");
        assertThat(policy).doesNotContain("SALES");
    }

    private static String policy(Class<?> controller) {
        return Arrays.stream(controller.getDeclaredMethods())
                .filter(method -> method.getName().equals("searchForSelection"))
                .findFirst().orElseThrow().getAnnotation(PreAuthorize.class).value();
    }
}
