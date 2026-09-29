package com.halerp.backend.audit.application;

import com.halerp.backend.audit.domain.*;
import com.halerp.backend.audit.persistence.AuditEventRepository;
import com.halerp.backend.einvoice.domain.EInvoiceDocumentType;
import com.halerp.backend.einvoice.domain.EInvoiceSubmissionStatus;
import com.halerp.backend.organization.domain.*;
import com.halerp.backend.shared.security.CurrentUser;
import com.halerp.backend.user.domain.AppUser;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.util.Map;
import java.util.List;
import java.util.UUID;
import java.util.Collections;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class AuditServiceTests {
    private final AuditEventRepository repository = mock(AuditEventRepository.class);
    private final CurrentUser currentUser = mock(CurrentUser.class);
    private final EntityManager entityManager = mock(EntityManager.class);
    private final AuditService service = new AuditService(repository, currentUser, entityManager);

    @Test
    void recordsAuthenticatedActorOrganizationAndSafeMetadata() {
        UUID organizationId = UUID.randomUUID(); UUID branchId = UUID.randomUUID();
        UUID actorId = UUID.randomUUID(); UUID entityId = UUID.randomUUID();
        Organization organization = mock(Organization.class); Branch branch = mock(Branch.class);
        AppUser actor = mock(AppUser.class);
        when(currentUser.organizationId()).thenReturn(organizationId); when(currentUser.userId()).thenReturn(actorId);
        when(entityManager.getReference(Organization.class, organizationId)).thenReturn(organization);
        when(entityManager.getReference(Branch.class, branchId)).thenReturn(branch);
        when(entityManager.getReference(AppUser.class, actorId)).thenReturn(actor);

        service.record(organizationId, branchId, AuditEntityType.SALE, entityId, AuditAction.COMPLETE,
                Map.of("fromStatus", "DRAFT", "toStatus", "COMPLETED", "amount", new BigDecimal("12.30")));

        ArgumentCaptor<AuditEvent> event = ArgumentCaptor.forClass(AuditEvent.class);
        verify(repository).save(event.capture());
        assertThat(event.getValue().getOrganization()).isSameAs(organization);
        assertThat(event.getValue().getBranch()).isSameAs(branch);
        assertThat(event.getValue().getActorUser()).isSameAs(actor);
        assertThat(event.getValue().getEntityType()).isEqualTo(AuditEntityType.SALE);
        assertThat(event.getValue().getEntityId()).isEqualTo(entityId);
        assertThat(event.getValue().getAction()).isEqualTo(AuditAction.COMPLETE);
        assertThat(event.getValue().getMetadata()).containsEntry("fromStatus", "DRAFT")
                .containsEntry("amount", new BigDecimal("12.30"));
    }

    @Test
    void rejectsUnknownKeysComplexValuesAndCrossOrganizationContext() {
        UUID organizationId = UUID.randomUUID(); when(currentUser.organizationId()).thenReturn(organizationId);
        assertThatThrownBy(() -> service.record(organizationId, null, AuditEntityType.USER, UUID.randomUUID(),
                AuditAction.UPDATE, Map.of("password", "secret"))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.record(organizationId, null, AuditEntityType.USER, UUID.randomUUID(),
                AuditAction.UPDATE, Map.of("username", new Object()))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.record(UUID.randomUUID(), null, AuditEntityType.USER, UUID.randomUUID(),
                AuditAction.UPDATE, Map.of())).isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(repository);
    }

    @Test
    void persistenceFailureIsNotSwallowed() {
        UUID organizationId = UUID.randomUUID(); UUID actorId = UUID.randomUUID();
        when(currentUser.organizationId()).thenReturn(organizationId); when(currentUser.userId()).thenReturn(actorId);
        when(entityManager.getReference(eq(Organization.class), eq(organizationId))).thenReturn(mock(Organization.class));
        when(entityManager.getReference(eq(AppUser.class), eq(actorId))).thenReturn(mock(AppUser.class));
        when(repository.save(any())).thenThrow(new IllegalStateException("persistence failed"));
        assertThatThrownBy(() -> service.record(organizationId, null, AuditEntityType.SALE, UUID.randomUUID(),
                AuditAction.CREATE, Map.of())).isInstanceOf(IllegalStateException.class);
    }

    @Test void acceptsChangedFieldNamesWithoutSensitiveValues() {
        assertThat(AuditService.safeMetadata(Map.of("changedFields", List.of("name", "phone"))))
                .containsEntry("changedFields", List.of("name", "phone"));
    }

    @Test void acceptsBoundedSubmissionMetadataAndEnumNames() {
        assertThat(AuditService.safeMetadata(Map.of(
                "invoiceNumber", "IZI2026000000001", "documentType", EInvoiceDocumentType.EARSIV,
                "status", EInvoiceSubmissionStatus.SUCCESS, "attemptCount", 0,
                "statusCode", "1300", "reason", "İptal gerekçesi\nYanlış alıcı.")))
                .containsEntry("documentType", "EARSIV")
                .containsEntry("status", "SUCCESS")
                .containsEntry("attemptCount", 0)
                .containsEntry("reason", "İptal gerekçesi\nYanlış alıcı.");
        assertThat(AuditService.safeMetadata(Map.of("invoiceNumber", "A".repeat(16),
                "documentType", "A".repeat(10), "status", "A".repeat(20),
                "attemptCount", Integer.MAX_VALUE, "statusCode", "0".repeat(10),
                "reason", "a".repeat(300)))).hasSize(6);
        assertThat(AuditService.safeMetadata(Map.of("statusCode", "", "reason", "")))
                .containsEntry("statusCode", "").containsEntry("reason", "");
        for (EInvoiceSubmissionStatus status : EInvoiceSubmissionStatus.values()) {
            assertThat(AuditService.safeMetadata(Map.of("status", status)))
                    .containsEntry("status", status.name());
        }
    }

    @Test void rejectsInvalidSubmissionTypesCountsAndStringBounds() {
        for (String key : List.of("invoiceNumber", "documentType", "status", "statusCode", "reason")) {
            assertThatThrownBy(() -> AuditService.safeMetadata(Map.of(key, true)))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> AuditService.safeMetadata(Map.of(key, List.of("value"))))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> AuditService.safeMetadata(Collections.singletonMap(key, null)))
                    .isInstanceOf(IllegalArgumentException.class);
        }
        for (Map<String, ?> invalid : List.of(
                Map.of("invoiceNumber", "A".repeat(17)), Map.of("invoiceNumber", " "),
                Map.of("documentType", "A".repeat(11)), Map.of("documentType", "eFatura"),
                Map.of("status", "A".repeat(21)), Map.of("status", "SUCCESS FAIL"),
                Map.of("statusCode", "0".repeat(11)), Map.of("reason", "a".repeat(301)),
                Map.of("attemptCount", -1), Map.of("attemptCount", 1L),
                Map.of("attemptCount", new BigDecimal("1.5")), Map.of("attemptCount", "1"))) {
            assertThatThrownBy(() -> AuditService.safeMetadata(invalid))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test void rejectsUnsafeSubmissionTextWithoutEchoingIt() {
        for (String key : List.of("invoiceNumber", "documentType", "status", "statusCode", "reason")) {
            for (String unsafe : List.of("<x/>", "a\u0000b", "a\u202Eb")) {
                assertThatThrownBy(() -> AuditService.safeMetadata(Map.of(key, unsafe)))
                        .isInstanceOf(IllegalArgumentException.class)
                        .hasMessage("Invalid audit metadata value for key: " + key)
                        .hasMessageNotContaining(unsafe);
            }
        }
    }

    @Test void continuesToRejectUnknownDocumentAndCredentialKeys() {
        for (String key : List.of("unknown", "password", "token", "sessionToken", "bearer",
                "encryptedCredentials", "contentBase64", "ubl", "xml", "providerRequest",
                "providerResponse", "webKey", "errorMessage")) {
            assertThatThrownBy(() -> AuditService.safeMetadata(Map.of(key, "synthetic content")))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test void correctionReasonHasItsOwnBoundedSafeTextContract() {
        assertThat(AuditService.safeMetadata(Map.of("correctionReason", "a".repeat(500))))
                .containsEntry("correctionReason", "a".repeat(500));
        assertThatThrownBy(() -> AuditService.safeMetadata(Map.of("correctionReason", "a".repeat(501))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> AuditService.safeMetadata(Map.of("correctionReason", "unsafe\u0000text")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Invalid audit metadata value for key: correctionReason")
                .hasMessageNotContaining("unsafe");
    }
}
