package com.halerp.backend.hks.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.hks.domain.*;
import com.halerp.backend.hks.persistence.*;
import com.halerp.backend.sale.persistence.SaleItemRepository;
import com.halerp.backend.shared.security.CurrentUser;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class HksRusumAssessmentServiceProvenanceTests {
    private final HksRusumAssessmentRepository assessments = mock(HksRusumAssessmentRepository.class);
    private final HksRusumNotificationTypeClassificationRepository classifications =
            mock(HksRusumNotificationTypeClassificationRepository.class);
    private final HksAccountRepository accounts = mock(HksAccountRepository.class);
    private final SaleItemRepository saleItems = mock(SaleItemRepository.class);
    private final HksKunyeAllocationRepository allocations = mock(HksKunyeAllocationRepository.class);
    private final HksNotificationRepository notifications = mock(HksNotificationRepository.class);
    private final HksRusumCalculationService calculation = mock(HksRusumCalculationService.class);
    private final CurrentUser current = mock(CurrentUser.class);
    private final EntityManager entityManager = mock(EntityManager.class);
    private final AuditService audit = mock(AuditService.class);
    private final HksRusumAssessmentService service = new HksRusumAssessmentService(assessments, classifications,
            accounts, saleItems, allocations, notifications, calculation, current, entityManager, audit);

    @Test void recomputeUsesTheAssessmentOriginalFrozenNotification() {
        UUID organizationId = UUID.randomUUID();
        UUID allocationId = UUID.randomUUID();
        HksKunyeAllocation allocation = mock(HksKunyeAllocation.class);
        HksRusumAssessment assessment = mock(HksRusumAssessment.class);
        HksNotification original = mock(HksNotification.class);
        when(current.organizationId()).thenReturn(organizationId);
        when(allocations.findByIdAndOrganizationId(allocationId, organizationId)).thenReturn(Optional.of(allocation));
        when(assessments.findByOrganizationIdAndKunyeAllocationId(organizationId, allocationId))
                .thenReturn(Optional.of(assessment));
        when(assessment.getInputNotification()).thenReturn(original);
        when(calculation.recompute(organizationId, allocation, original))
                .thenThrow(new HksInvalidRequestException("synthetic stop after provenance selection"));

        assertThatThrownBy(() -> service.recompute(allocationId))
                .isInstanceOf(HksInvalidRequestException.class)
                .hasMessageContaining("synthetic stop");

        verify(calculation).recompute(organizationId, allocation, original);
        verifyNoInteractions(notifications);
    }

    @Test void legacyAssessmentWithoutProvenanceCannotGuessANotificationForRecompute() {
        UUID organizationId = UUID.randomUUID();
        UUID allocationId = UUID.randomUUID();
        HksKunyeAllocation allocation = mock(HksKunyeAllocation.class);
        HksRusumAssessment legacy = mock(HksRusumAssessment.class);
        when(current.organizationId()).thenReturn(organizationId);
        when(allocations.findByIdAndOrganizationId(allocationId, organizationId)).thenReturn(Optional.of(allocation));
        when(assessments.findByOrganizationIdAndKunyeAllocationId(organizationId, allocationId))
                .thenReturn(Optional.of(legacy));
        when(legacy.getInputNotification()).thenReturn(null);

        assertThatThrownBy(() -> service.recompute(allocationId))
                .isInstanceOf(HksInvalidRequestException.class)
                .hasMessageContaining("provenance is unverified");

        verifyNoInteractions(calculation, notifications);
    }
}
