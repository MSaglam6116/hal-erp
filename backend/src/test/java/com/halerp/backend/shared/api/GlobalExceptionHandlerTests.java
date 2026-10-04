package com.halerp.backend.shared.api;

import com.halerp.backend.einvoice.application.EInvoiceConfigurationConflictException;
import com.halerp.backend.organization.application.DuplicateBranchCodeException;
import org.junit.jupiter.api.Test;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.annotation.ExceptionHandlerMethodResolver;

import java.util.Arrays;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.standaloneSetup;

class GlobalExceptionHandlerTests {
    @Test
    void eInvoiceConflictHasOneOwnerAndAllGenericConflictMappingsRemainResolvable() throws Exception {
        var resolver = new ExceptionHandlerMethodResolver(GlobalExceptionHandler.class);
        assertThat(resolver.resolveMethodByExceptionType(EInvoiceConfigurationConflictException.class))
                .isEqualTo(GlobalExceptionHandler.class.getMethod("handleEInvoiceConfigurationConflict",
                        RuntimeException.class, jakarta.servlet.http.HttpServletRequest.class));
        long explicitOwners = Arrays.stream(GlobalExceptionHandler.class.getDeclaredMethods())
                .map(method -> method.getAnnotation(ExceptionHandler.class))
                .filter(annotation -> annotation != null)
                .filter(annotation -> Arrays.asList(annotation.value())
                        .contains(EInvoiceConfigurationConflictException.class))
                .count();
        assertThat(explicitOwners).isEqualTo(1);

        var generic = GlobalExceptionHandler.class.getMethod("handleDuplicateCode",
                RuntimeException.class, jakarta.servlet.http.HttpServletRequest.class);
        for (var exceptionType : generic.getAnnotation(ExceptionHandler.class).value()) {
            assertThat(resolver.resolveMethodByExceptionType(exceptionType)).isEqualTo(generic);
        }
    }

    @Test
    void eInvoiceConflictPreservesItsHttpContract() throws Exception {
        assertConflictContract(new EInvoiceConfigurationConflictException("Already reserved"));
    }

    @Test
    void genericDuplicateConflictPreservesItsHttpContract() throws Exception {
        assertConflictContract(new DuplicateBranchCodeException(UUID.randomUUID(), "MAIN"));
    }

    @Test
    void unavailableProviderEncryptionIsLocalizedWithoutChangingFailClosedStatus() throws Exception {
        for (RuntimeException exception : java.util.List.of(
                new com.halerp.backend.hks.integration.security.HksKeyUnavailableException(),
                new com.halerp.backend.einvoice.integration.security.EInvoiceKeyUnavailableException())) {
            var mvc = standaloneSetup(new ThrowingController(exception))
                    .setControllerAdvice(new GlobalExceptionHandler()).build();
            String module = exception instanceof com.halerp.backend.hks.integration.security.HksKeyUnavailableException ? "HKS" : "E-belge";
            mvc.perform(get("/test/conflict"))
                    .andExpect(status().isServiceUnavailable())
                    .andExpect(jsonPath("$.message").value(module + " hesabı kaydedilemedi. Yöneticinizin güvenli kimlik bilgisi saklama yapılandırmasını tamamlaması gerekiyor."));
        }
    }

    @Test
    void branchPolicyRejectionRetainsConflictContractWithActionableBusinessWording() throws Exception {
        var exception = new com.halerp.backend.organization.application.OperatingModeViolationException(
                com.halerp.backend.organization.domain.BusinessMode.COMMISSION_AGENT,
                com.halerp.backend.organization.domain.OperatingModePolicy.TRADER_ONLY);
        assertThat(exception.getMessage()).contains("komisyon / emanet", "yöneticinizden")
                .doesNotContain("COMMISSION_AGENT", "TRADER_ONLY");
        assertConflictContract(exception);
    }

    private void assertConflictContract(RuntimeException exception) throws Exception {
        var mvc = standaloneSetup(new ThrowingController(exception))
                .setControllerAdvice(new GlobalExceptionHandler()).build();
        mvc.perform(get("/test/conflict"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(jsonPath("$.message").value(exception.getMessage()))
                .andExpect(jsonPath("$.path").value("/test/conflict"))
                .andExpect(jsonPath("$.code").value(nullValue()))
                .andExpect(jsonPath("$.validationErrors").isEmpty())
                .andExpect(jsonPath("$.details").isEmpty())
                .andExpect(jsonPath("$.fieldErrors").isEmpty());
    }

    @RestController
    static class ThrowingController {
        private final RuntimeException exception;

        ThrowingController(RuntimeException exception) {
            this.exception = exception;
        }

        @GetMapping("/test/conflict")
        public void conflict() {
            throw exception;
        }
    }
}
