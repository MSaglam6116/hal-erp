package com.halerp.backend.einvoice.domain;

import com.halerp.backend.organization.domain.Organization;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

class EInvoiceSubmissionTests {
    private final EInvoiceSubmission submission = efatura("IZI2026000000001", "uuid-1");

    @Test void startsPendingAndMovesToProcessingOnAcceptedEfaturaSend() {
        assertThat(submission.getStatus()).isEqualTo(EInvoiceSubmissionStatus.PENDING);
        submission.recordSendAttempt(true, Instant.now(), null, null, null);
        assertThat(submission.getStatus()).isEqualTo(EInvoiceSubmissionStatus.PROCESSING);
        assertThat(submission.getAttemptCount()).isEqualTo(1);
        assertThat(submission.getSentAt()).isNotNull();
    }

    @Test void anAcceptedEarsivSendIsImmediatelySuccessfulNoAsyncGibConfirmationStep() {
        EInvoiceSubmission earsiv = earsiv("EAR2026000000001", "uuid-2");
        earsiv.recordSendAttempt(true, Instant.now(), null, null, "web-key-1");
        assertThat(earsiv.getStatus()).isEqualTo(EInvoiceSubmissionStatus.SUCCESS);
        assertThat(earsiv.getWebKey()).isEqualTo("web-key-1");
    }

    @Test void rejectedSendMovesToRetryWaitAndKeepsTheError() {
        submission.recordSendAttempt(false, Instant.now(), "HTTP_ERROR", "connection refused", null);
        assertThat(submission.getStatus()).isEqualTo(EInvoiceSubmissionStatus.RETRY_WAIT);
        assertThat(submission.getLastErrorCategory()).isEqualTo("HTTP_ERROR");
        assertThat(submission.getLastErrorMessage()).isEqualTo("connection refused");
        assertThat(submission.getSentAt()).isNull();
    }

    @Test void retryAttemptsRemainOnTheSameLogicalSubmission() {
        UUID originalId = submission.getId();
        submission.recordSendAttempt(false, Instant.now(), "HTTP_ERROR", "first failure", null);
        submission.recordSendAttempt(true, Instant.now(), null, null, null);

        assertThat(submission.getId()).isEqualTo(originalId);
        assertThat(submission.getAttemptCount()).isEqualTo(2);
        assertThat(submission.getStatus()).isEqualTo(EInvoiceSubmissionStatus.PROCESSING);
        assertThat(submission.getLastErrorCategory()).isNull();
    }

    @Test void gibCode1300MeansSuccessAndTerminalErrorCodesMeanFailed() {
        submission.recordSendAttempt(true, Instant.now(), null, null, null);
        submission.recordStatus(Instant.now(), "1300", "BASARIYLA TAMAMLANDI", null);
        assertThat(submission.getStatus()).isEqualTo(EInvoiceSubmissionStatus.SUCCESS);

        EInvoiceSubmission failing = efatura("IZI2026000000002", "uuid-3");
        failing.recordSendAttempt(true, Instant.now(), null, null, null);
        failing.recordStatus(Instant.now(), "1160", "XML SEMA KONTROLUNDEN GECEMEDI", null);
        assertThat(failing.getStatus()).isEqualTo(EInvoiceSubmissionStatus.FAILED);
    }

    @Test void transientGibCodesReturnToRetryWaitWithoutLosingHistory() {
        submission.recordSendAttempt(true, Instant.now(), null, null, null);
        submission.recordStatus(Instant.now(), "1220", "HEDEFTEN SISTEM YANITI GELMEDI", null);
        assertThat(submission.getStatus()).isEqualTo(EInvoiceSubmissionStatus.RETRY_WAIT);
    }

    @Test void unknownOrBlankGibCodeLeavesCurrentStatusUnchanged() {
        submission.recordSendAttempt(true, Instant.now(), null, null, null);
        submission.recordStatus(Instant.now(), null, null, null);
        assertThat(submission.getStatus()).isEqualTo(EInvoiceSubmissionStatus.PROCESSING);
    }

    @Test void anEarsivStatusRefreshNeverOverridesTheAlreadyFinalSuccessStatus() {
        EInvoiceSubmission earsiv = earsiv("EAR2026000000002", "uuid-4");
        earsiv.recordSendAttempt(true, Instant.now(), null, null, "web-key-2");
        earsiv.recordStatus(Instant.now(), "SOME_UNDOCUMENTED_TEXT", "desc", "web-key-2-refreshed");
        assertThat(earsiv.getStatus()).isEqualTo(EInvoiceSubmissionStatus.SUCCESS);
        assertThat(earsiv.getWebKey()).isEqualTo("web-key-2-refreshed");
    }

    @Test void cancellingASuccessfulEarsivInvoiceMarksItCancelled() {
        EInvoiceSubmission earsiv = earsiv("EAR2026000000003", "uuid-5");
        earsiv.recordSendAttempt(true, Instant.now(), null, null, "web-key-3");
        earsiv.cancel(Instant.now(), "customer requested a cancellation");
        assertThat(earsiv.getStatus()).isEqualTo(EInvoiceSubmissionStatus.CANCELLED);
        assertThat(earsiv.getGibStatusDescription()).isEqualTo("customer requested a cancellation");
    }

    @Test void anEfaturaSubmissionCannotBeCancelledThroughTheArchiveFlow() {
        submission.recordSendAttempt(true, Instant.now(), null, null, null);
        assertThatThrownBy(() -> submission.cancel(Instant.now(), "reason")).isInstanceOf(IllegalStateException.class);
    }

    @Test void aPendingEarsivSubmissionCannotBeCancelledBeforeItEverSucceeded() {
        EInvoiceSubmission earsiv = earsiv("EAR2026000000004", "uuid-6");
        assertThatThrownBy(() -> earsiv.cancel(Instant.now(), "reason")).isInstanceOf(IllegalStateException.class);
    }

    @Test void efaturaRequiresAReceiverAliasButEarsivDoesNot() {
        assertThatThrownBy(() -> new EInvoiceSubmission(mock(Organization.class), mock(EInvoiceAccount.class),
                EInvoiceDocumentType.EFATURA, null, "IZI2026000000005", "uuid-7", "2222222222", null))
                .isInstanceOf(IllegalArgumentException.class);
        EInvoiceSubmission earsiv = new EInvoiceSubmission(mock(Organization.class), mock(EInvoiceAccount.class),
                EInvoiceDocumentType.EARSIV, null, "EAR2026000000005", "uuid-8", "2222222222", null);
        assertThat(earsiv.getReceiverAlias()).isNull();
    }

    private static EInvoiceSubmission efatura(String invoiceNumber, String uuid) {
        return new EInvoiceSubmission(mock(Organization.class), mock(EInvoiceAccount.class),
                EInvoiceDocumentType.EFATURA, null, invoiceNumber, uuid, "2222222222",
                "urn:mail:receiver@izibiz.com.tr");
    }
    private static EInvoiceSubmission earsiv(String invoiceNumber, String uuid) {
        return new EInvoiceSubmission(mock(Organization.class), mock(EInvoiceAccount.class),
                EInvoiceDocumentType.EARSIV, UUID.randomUUID(), invoiceNumber, uuid, "33333333333", null);
    }
}
