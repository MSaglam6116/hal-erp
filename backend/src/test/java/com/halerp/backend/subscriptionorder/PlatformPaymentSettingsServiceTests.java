package com.halerp.backend.subscriptionorder;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.AuditAction;
import com.halerp.backend.audit.domain.AuditEntityType;
import com.halerp.backend.platform.api.dto.PlatformPaymentSettingsRequest;
import com.halerp.backend.platform.application.PlatformPaymentSettingsService;
import com.halerp.backend.platform.domain.PlatformPaymentSettings;
import com.halerp.backend.platform.persistence.PlatformPaymentSettingsRepository;
import com.halerp.backend.shared.security.CurrentUser;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class PlatformPaymentSettingsServiceTests {
    private static final Instant NOW = Instant.parse("2032-03-04T10:15:30Z");
    private final PlatformPaymentSettingsRepository settings = mock(PlatformPaymentSettingsRepository.class);
    private final CurrentUser currentUser = mock(CurrentUser.class);
    private final AuditService audit = mock(AuditService.class);
    private final PlatformPaymentSettingsService service = new PlatformPaymentSettingsService(
            settings, currentUser, audit, Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void superAdminUpdatesAndNormalizesTheSingletonPaymentSettings() {
        UUID actor = UUID.randomUUID();
        UUID settingId = UUID.randomUUID();
        PlatformPaymentSettings existing = new PlatformPaymentSettings(
                "Old Holder", "Old Bank", "TR200000000000000000000001",
                null, "Old instruction", false, actor, NOW.minusSeconds(60));
        ReflectionTestUtils.setField(existing, "id", settingId);
        when(currentUser.isPlatformAdmin()).thenReturn(true);
        when(currentUser.userId()).thenReturn(actor);
        when(settings.findBySettingKeyForUpdate(PlatformPaymentSettings.KEY)).thenReturn(Optional.of(existing));
        when(settings.saveAndFlush(existing)).thenReturn(existing);

        var response = service.update(new PlatformPaymentSettingsRequest(
                "  HAL ERP A.Ş.  ", "  Test Bankası  ", "tr90 0000 0000 0000 0000 0000 02",
                "  Merkez Şube  ", "  Referans numarasını açıklamaya yazın.  ", true, 0L));

        assertThat(response.id()).isEqualTo(settingId);
        assertThat(response.accountHolderName()).isEqualTo("HAL ERP A.Ş.");
        assertThat(response.bankName()).isEqualTo("Test Bankası");
        assertThat(response.iban()).isEqualTo("TR900000000000000000000002");
        assertThat(response.accountDetails()).isEqualTo("Merkez Şube");
        assertThat(response.instructionText()).isEqualTo("Referans numarasını açıklamaya yazın.");
        assertThat(response.active()).isTrue();
        assertThat(response.updatedAt()).isEqualTo(NOW);
        verify(audit).recordPlatform(isNull(), eq(AuditEntityType.PLATFORM_PAYMENT_SETTINGS), eq(settingId),
                eq(AuditAction.UPDATE), argThat(metadata ->
                        Boolean.FALSE.equals(metadata.get("fromActive"))
                                && Boolean.TRUE.equals(metadata.get("toActive"))
                                && "Old Bank · ****0001".equals(metadata.get("fromDestination"))
                                && "Test Bankası · ****0002".equals(metadata.get("toDestination"))));
    }

    @Test
    void invalidTurkishIbanChecksumIsRejected() {
        assertThatThrownBy(() -> new PlatformPaymentSettings("Holder", "Bank", "TR100000000000000000000001",
                null, "Instruction", true, UUID.randomUUID(), NOW)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void organizationActorCannotReadOrUpdatePlatformPaymentSettings() {
        when(currentUser.isPlatformAdmin()).thenReturn(false);
        PlatformPaymentSettingsRequest request = new PlatformPaymentSettingsRequest(
                "Holder", "Bank", "TR200000000000000000000001", null, "Instruction", true, null);

        assertThatThrownBy(service::getPlatform).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> service.update(request)).isInstanceOf(AccessDeniedException.class);

        verifyNoInteractions(settings, audit);
    }
}
