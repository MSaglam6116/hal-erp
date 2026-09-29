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
        UUID token = UUID.randomUUID();
        earsiv.reserveCancellation(Instant.now(), "customer requested a cancellation", token);
        assertThat(earsiv.getStatus()).isEqualTo(EInvoiceSubmissionStatus.CANCELLATION_PENDING);
        earsiv.completeCancellation(Instant.now(), token);
        assertThat(earsiv.getStatus()).isEqualTo(EInvoiceSubmissionStatus.CANCELLED);
        assertThat(earsiv.getGibStatusDescription()).isEqualTo("customer requested a cancellation");
    }

    @Test void anEfaturaSubmissionCannotBeCancelledThroughTheArchiveFlow() {
        submission.recordSendAttempt(true, Instant.now(), null, null, null);
        assertThatThrownBy(() -> submission.reserveCancellation(Instant.now(), "reason", UUID.randomUUID()))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test void aPendingEarsivSubmissionCannotBeCancelledBeforeItEverSucceeded() {
        EInvoiceSubmission earsiv = earsiv("EAR2026000000004", "uuid-6");
        assertThatThrownBy(() -> earsiv.reserveCancellation(Instant.now(), "reason", UUID.randomUUID()))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test void onlyTheClaimOwnerCanCompleteOrReleaseCancellation() {
        EInvoiceSubmission earsiv = earsiv("EAR2026000000006", "uuid-9");
        earsiv.recordSendAttempt(true, Instant.now(), null, null, "web-key");
        UUID owner = UUID.randomUUID();
        earsiv.reserveCancellation(Instant.now(), "reason", owner);

        assertThatThrownBy(() -> earsiv.completeCancellation(Instant.now(), UUID.randomUUID()))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> earsiv.releaseCancellation(UUID.randomUUID()))
                .isInstanceOf(IllegalStateException.class);
        assertThat(earsiv.getStatus()).isEqualTo(EInvoiceSubmissionStatus.CANCELLATION_PENDING);
        assertThat(earsiv.getCancellationToken()).isEqualTo(owner);
    }

    @Test void explicitRejectionReleasesTheClaimButUncertainOutcomeRetainsIt() {
        EInvoiceSubmission rejected = successfulEarsiv("EAR2026000000007", "uuid-10");
        UUID rejectedToken = UUID.randomUUID();
        rejected.reserveCancellation(Instant.now(), "reason", rejectedToken);
        rejected.rejectCancellation(rejectedToken, "BUSINESS_ERROR", "rejected");
        assertThat(rejected.getStatus()).isEqualTo(EInvoiceSubmissionStatus.SUCCESS);
        assertThat(rejected.getCancellationToken()).isNull();

        EInvoiceSubmission uncertain = successfulEarsiv("EAR2026000000008", "uuid-11");
        UUID uncertainToken = UUID.randomUUID();
        uncertain.reserveCancellation(Instant.now(), "reason", uncertainToken);
        uncertain.recordCancellationUncertain(Instant.now(), uncertainToken, "TIMEOUT", "uncertain");
        assertThat(uncertain.getStatus()).isEqualTo(EInvoiceSubmissionStatus.CANCELLATION_PENDING);
        assertThat(uncertain.getCancellationToken()).isEqualTo(uncertainToken);
    }

    @Test void cancellationReasonUsesOneThreeHundredCharacterContractWithoutTruncation() {
        EInvoiceSubmission earsiv = successfulEarsiv("EAR2026000000009", "uuid-12");
        String maximum = "İ".repeat(EInvoiceCancellationReason.MAX_LENGTH);
        earsiv.reserveCancellation(Instant.now(), maximum, UUID.randomUUID());
        assertThat(earsiv.getCancellationReason()).isEqualTo(maximum);

        EInvoiceSubmission tooLong = successfulEarsiv("EAR2026000000010", "uuid-13");
        assertThatThrownBy(() -> tooLong.reserveCancellation(Instant.now(), maximum + "X", UUID.randomUUID()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("300");
        assertThatThrownBy(() -> tooLong.reserveCancellation(
                Instant.now(), "<script>unsafe</script>", UUID.randomUUID()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("invalid characters");
        assertThatThrownBy(() -> tooLong.reserveCancellation(
                Instant.now(), "\u0000reason", UUID.randomUUID()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("invalid characters");
    }

    @Test void cancellationClaimBlocksFurtherSendAttempts() {
        EInvoiceSubmission earsiv = successfulEarsiv("EAR2026000000011", "uuid-14");
        earsiv.reserveCancellation(Instant.now(), "reason", UUID.randomUUID());

        assertThatThrownBy(() -> earsiv.recordSendAttempt(true, Instant.now(), null, null, "web-key"))
                .isInstanceOf(IllegalStateException.class);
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
    private static EInvoiceSubmission successfulEarsiv(String invoiceNumber, String uuid) {
        EInvoiceSubmission submission = earsiv(invoiceNumber, uuid);
        submission.recordSendAttempt(true, Instant.now(), null, null, "web-key");
        return submission;
    }
}
