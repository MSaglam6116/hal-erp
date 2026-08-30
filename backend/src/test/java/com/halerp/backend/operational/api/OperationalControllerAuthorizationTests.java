package com.halerp.backend.operational.api;

import com.halerp.backend.operational.application.OperationalNoteService;
import com.halerp.backend.operational.application.OperationalNotificationService;
import com.halerp.backend.operational.application.OperationalReminderService;
import com.halerp.backend.operational.api.dto.NoteRequest;
import com.halerp.backend.operational.api.dto.ReminderRequest;
import com.halerp.backend.operational.domain.OperationalEntityType;
import com.halerp.backend.operational.domain.ReminderPriority;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@SpringBootTest
class OperationalControllerAuthorizationTests {
    @Autowired OperationalNoteController notes;
    @Autowired OperationalReminderController reminders;
    @Autowired OperationalNotificationController notifications;
    @MockitoBean OperationalNoteService noteService;
    @MockitoBean OperationalReminderService reminderService;
    @MockitoBean OperationalNotificationService notificationService;

    @AfterEach void clear() {
        SecurityContextHolder.clearContext();
        reset(noteService, reminderService, notificationService);
    }

    @Test void everyPilotRoleReachesOperationalEndpointsThroughMethodSecurity() {
        for (String role : new String[]{"ORG_ADMIN", "MANAGER", "SALES", "RECEIVING", "CASHIER"}) {
            authenticate(role);
            reminders.list(null, null, null, null, null, null, null, null, null, null, 0, 25);
            notes.list(OperationalEntityType.CUSTOMER, UUID.randomUUID());
            notifications.list(null, null, 0, 25);
        }
        verify(reminderService, times(5)).list(any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), anyInt(), anyInt());
        verify(noteService, times(5)).list(any(), any());
        verify(notificationService, times(5)).list(any(), any(), anyInt(), anyInt());
    }

    @Test void reminderMutationEndpointsAreSecuredAndDelegateOnlyForAllowedRole() {
        UUID id = UUID.randomUUID();
        ReminderRequest request = new ReminderRequest("P26", null, Instant.parse("2026-08-30T09:00:00Z"), ReminderPriority.NORMAL, null, null, null);
        authenticate("ORG_ADMIN");
        reminders.get(id); reminders.create(request); reminders.update(id, request); reminders.complete(id); reminders.cancel(id);
        verify(reminderService).get(id); verify(reminderService).create(request); verify(reminderService).update(id, request); verify(reminderService).complete(id); verify(reminderService).cancel(id);
        authenticate("AUDITOR");
        assertThatThrownBy(() -> reminders.get(id)).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> reminders.create(request)).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> reminders.update(id, request)).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> reminders.complete(id)).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> reminders.cancel(id)).isInstanceOf(AccessDeniedException.class);
    }

    @Test void noteMutationAndNotificationEndpointsAreSecured() {
        UUID id = UUID.randomUUID();
        NoteRequest request = new NoteRequest(OperationalEntityType.CUSTOMER, UUID.randomUUID(), null, "P26");
        authenticate("MANAGER");
        notes.create(request); notes.update(id, request); notes.archive(id);
        verify(noteService).create(request); verify(noteService).update(id, request); verify(noteService).archive(id);
        authenticate("AUDITOR");
        assertThatThrownBy(() -> notes.create(request)).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> notes.update(id, request)).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> notes.archive(id)).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> notifications.list(null, null, 0, 25)).isInstanceOf(AccessDeniedException.class);
    }

    private void authenticate(String role) {
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("p26", "n/a", "ROLE_" + role));
    }
}
