package com.halerp.backend.operational.application;

import com.halerp.backend.operational.persistence.OperationalNotificationRepository;
import com.halerp.backend.shared.security.CurrentUser;
import com.halerp.backend.user.domain.UserRole;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class OperationalNotificationServiceAuthorizationTests {
    @Test void riskRowsFollowCustomerReadRolesWhileReminderRowsRemainAssigneeScoped() {
        UUID organizationId = UUID.randomUUID(), userId = UUID.randomUUID();
        for (UserRole role : UserRole.values()) {
            OperationalNotificationRepository repository = mock(OperationalNotificationRepository.class);
            CurrentUser current = mock(CurrentUser.class);
            when(current.organizationId()).thenReturn(organizationId);
            when(current.userId()).thenReturn(userId);
            when(current.hasRole(role)).thenReturn(true);
            when(repository.find(any(), any(), anyBoolean(), anyBoolean(), any(), any(), any(), any())).thenReturn(Page.empty());

            new OperationalNotificationService(repository, current, new com.halerp.backend.customer.application.CustomerRiskBusinessDate(java.time.Clock.systemUTC())).list(null, null, 0, 25);

            boolean customerReadable = role == UserRole.ORG_ADMIN || role == UserRole.MANAGER
                    || role == UserRole.SALES || role == UserRole.CASHIER;
            verify(repository).find(eq(organizationId), eq(userId), eq(customerReadable),
                    eq(role == UserRole.ORG_ADMIN), isNull(), isNull(), any(java.time.LocalDate.class), any());
        }
    }
}
