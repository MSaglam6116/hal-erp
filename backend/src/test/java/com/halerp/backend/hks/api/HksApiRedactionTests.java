package com.halerp.backend.hks.api;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import tools.jackson.databind.json.JsonMapper;
import com.halerp.backend.hks.api.dto.*;
import com.halerp.backend.hks.domain.*;
import com.halerp.backend.shared.api.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.mock.web.MockHttpServletRequest;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

class HksApiRedactionTests {
    @Test void responseContainsOnlyConfigurationFlagsAndNeverCredentialMaterial() throws Exception {
        HksAccountResponse response = new HksAccountResponse(UUID.randomUUID(), UUID.randomUUID(), "Primary", null,
                HksAccountMode.READ_ONLY, false, HksAccountHealthStatus.NOT_CHECKED, null,
                null, null, null,
                true, true, true, true, 3, 4, Instant.now(), Instant.now(), Instant.now());
        String json = JsonMapper.builder().build().writeValueAsString(response);
        assertThat(json).contains("usernameConfigured", "passwordConfigured", "servicePasswordConfigured")
                .doesNotContain("ciphertext", "nonce", "\"servicePassword\":", "\"username\":", "\"password\":");
    }

    @Test void credentialBearingRequestToStringsAreRedacted() {
        var credentials = new HksCredentialsRequest("top-secret-user", "top-secret-pass", "top-secret-service");
        var create = new CreateHksAccountRequest("Primary", null, credentials);
        assertThat(credentials.toString()).doesNotContain("top-secret");
        assertThat(create.toString()).doesNotContain("top-secret");
    }

    @Test void databaseDiagnosticsCannotCopyCredentialMaterialIntoApplicationLogs() {
        Logger logger = (Logger) LoggerFactory.getLogger(GlobalExceptionHandler.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            var request = new MockHttpServletRequest("POST", "/api/hks/accounts");
            var exception = new DataIntegrityViolationException("persistence failed",
                    new IllegalStateException("failing row contains top-secret-ciphertext-and-nonce"));

            var response = new GlobalExceptionHandler().handleDataIntegrity(exception, request);

            assertThat(appender.list).extracting(ILoggingEvent::getFormattedMessage)
                    .allMatch(message -> !message.contains("top-secret"));
            assertThat(response.getBody().toString()).doesNotContain("top-secret");
        } finally {
            logger.detachAppender(appender);
            appender.stop();
        }
    }
}
