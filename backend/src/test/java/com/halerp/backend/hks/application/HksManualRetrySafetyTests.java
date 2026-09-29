package com.halerp.backend.hks.application;

import com.halerp.backend.hks.api.dto.HksNotificationActionRequest;
import com.halerp.backend.hks.domain.*;
import com.halerp.backend.hks.persistence.HksNotificationRepository;
import com.halerp.backend.hks.persistence.HksSubmissionAttemptRepository;
import com.halerp.backend.shared.security.CurrentUser;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class HksManualRetrySafetyTests {
    private final HksNotificationRepository notifications = mock(HksNotificationRepository.class);
    private final HksSubmissionAttemptRepository attempts = mock(HksSubmissionAttemptRepository.class);
    private final CurrentUser current = mock(CurrentUser.class);
    private final HksNotificationService service = new HksNotificationService(notifications, attempts,
            null, null, null, null, null, null, null, null, null, null, null, null, null, current, null, null, null);

    @Test void receivedBusinessOrAuthenticationResponseCannotRetrySameImmutablePayload() {
        for (HksSubmissionOutcome outcome : new HksSubmissionOutcome[]{
                HksSubmissionOutcome.BUSINESS_REJECTION, HksSubmissionOutcome.AUTHENTICATION_FAILURE,
                HksSubmissionOutcome.HTTP_ERROR}) {
            Fixture fixture = fixture(HksNotificationStatus.FAILED_FINAL,
                    HksDeliveryCertainty.RESPONSE_RECEIVED, outcome);
            assertThatThrownBy(() -> service.approveSafeRetry(fixture.id, new HksNotificationActionRequest("reviewed")))
                    .isInstanceOf(HksInvalidRequestException.class);
            verify(fixture.notification, never()).approveProvenSafeRetry(any(), any(), anyString());
        }
    }

    @Test void uncertainOutcomeCannotRetryEvenIfAttemptMetadataClaimsNotSent() {
        Fixture fixture = fixture(HksNotificationStatus.UNKNOWN_OUTCOME,
                HksDeliveryCertainty.NOT_SENT, HksSubmissionOutcome.CONNECTION_FAILURE);
        assertThatThrownBy(() -> service.approveSafeRetry(fixture.id, new HksNotificationActionRequest("reviewed")))
                .isInstanceOf(HksInvalidRequestException.class);
        verify(fixture.notification, never()).approveProvenSafeRetry(any(), any(), anyString());
    }

    private Fixture fixture(HksNotificationStatus status, HksDeliveryCertainty certainty,
                            HksSubmissionOutcome outcome) {
        UUID org = UUID.randomUUID(), id = UUID.randomUUID();
        when(current.organizationId()).thenReturn(org);
        HksNotification notification = mock(HksNotification.class);
        when(notification.getStatus()).thenReturn(status);
        when(notifications.findForUpdate(id, org)).thenReturn(Optional.of(notification));
        HksSubmissionAttempt attempt = mock(HksSubmissionAttempt.class);
        when(attempt.getDeliveryCertainty()).thenReturn(certainty);
        when(attempt.getTransportOutcome()).thenReturn(outcome);
        when(attempts.findFirstByNotificationIdAndOrganizationIdOrderByAttemptNumberDesc(id, org))
                .thenReturn(Optional.of(attempt));
        return new Fixture(id, notification);
    }

    private record Fixture(UUID id, HksNotification notification) {}
}
