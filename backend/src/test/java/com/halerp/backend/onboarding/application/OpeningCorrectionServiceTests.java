package com.halerp.backend.onboarding.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.financial.application.FinancialLedgerService;
import com.halerp.backend.financial.persistence.FinancialMovementRepository;
import com.halerp.backend.inventory.domain.InventoryMovement;
import com.halerp.backend.inventory.domain.Lot;
import com.halerp.backend.inventory.persistence.InventoryMovementRepository;
import com.halerp.backend.inventory.persistence.LotRemainingProjection;
import com.halerp.backend.inventory.persistence.LotRepository;
import com.halerp.backend.onboarding.domain.OpeningInventoryRecord;
import com.halerp.backend.onboarding.domain.OpeningInventoryStatus;
import com.halerp.backend.onboarding.persistence.OpeningInventoryRecordRepository;
import com.halerp.backend.organization.domain.Branch;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.shared.domain.UnitOfMeasure;
import com.halerp.backend.shared.security.CurrentUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class OpeningCorrectionServiceTests {
    private final FinancialMovementRepository financials = mock(FinancialMovementRepository.class);
    private final FinancialLedgerService ledger = mock(FinancialLedgerService.class);
    private final OpeningInventoryRecordRepository openings = mock(OpeningInventoryRecordRepository.class);
    private final LotRepository lots = mock(LotRepository.class);
    private final InventoryMovementRepository movements = mock(InventoryMovementRepository.class);
    private final CurrentUser current = mock(CurrentUser.class);
    private final AuditService audit = mock(AuditService.class);
    private final OpeningCorrectionService service = new OpeningCorrectionService(
            financials, ledger, openings, lots, movements, current, audit);
    private final UUID organizationId = UUID.randomUUID(), branchId = UUID.randomUUID();
    private final UUID openingId = UUID.randomUUID(), lotId = UUID.randomUUID(), reversalId = UUID.randomUUID();
    private final OpeningInventoryRecord opening = mock(OpeningInventoryRecord.class);
    private final Lot lot = mock(Lot.class);

    @BeforeEach
    void prepareValidOpening() {
        Organization organization = mock(Organization.class);
        Branch branch = mock(Branch.class);
        LotRemainingProjection remaining = mock(LotRemainingProjection.class);
        InventoryMovement reversal = mock(InventoryMovement.class);
        when(current.organizationId()).thenReturn(organizationId);
        when(openings.findByIdForUpdate(openingId)).thenReturn(Optional.of(opening));
        when(opening.getOrganization()).thenReturn(organization);
        when(organization.getId()).thenReturn(organizationId);
        when(opening.getBranch()).thenReturn(branch);
        when(branch.getId()).thenReturn(branchId);
        when(opening.getStatus()).thenReturn(OpeningInventoryStatus.ACTIVE);
        when(opening.getQuantity()).thenReturn(new BigDecimal("10.000"));
        when(opening.getUnit()).thenReturn(UnitOfMeasure.KG);
        when(opening.getReason()).thenReturn("İlk açılış nedeni");
        when(lots.findByOpeningInventoryIdForUpdate(openingId)).thenReturn(Optional.of(lot));
        when(lot.getId()).thenReturn(lotId);
        when(lot.isActive()).thenReturn(true);
        when(movements.countByLotIdIn(anySet())).thenReturn(1L);
        when(remaining.getRemainingQuantity()).thenReturn(new BigDecimal("10.000"));
        when(movements.summarizeRemainingByLotIds(anySet())).thenReturn(List.of(remaining));
        when(movements.saveAndFlush(any(InventoryMovement.class))).thenReturn(reversal);
        when(reversal.getId()).thenReturn(reversalId);
    }

    @Test
    void successfulInventoryCorrectionPreservesOriginalReasonAndAuditsCorrectionReason() {
        assertThat(service.reverseInventory(openingId, LocalDate.of(2026, 9, 29), "  Sayım farkı düzeltmesi  "))
                .isEqualTo(reversalId);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, ?>> metadata = ArgumentCaptor.forClass(Map.class);
        verify(audit).record(eq(organizationId), eq(branchId), any(), eq(openingId), any(), metadata.capture());
        assertThat(metadata.getValue().get("correctionReason")).isEqualTo("Sayım farkı düzeltmesi");
        assertThat(opening.getReason()).isEqualTo("İlk açılış nedeni");
        verify(opening).reverse();
        verify(lot).deactivate();
    }

    @Test
    void invalidReasonFailsBeforeAnyInventoryMutationWithoutTruncation() {
        assertThatThrownBy(() -> service.reverseInventory(openingId, LocalDate.now(), "unsafe\u0000reason"))
                .isInstanceOf(OnboardingImportException.class);
        assertThatThrownBy(() -> service.reverseInventory(openingId, LocalDate.now(), "a".repeat(501)))
                .isInstanceOf(OnboardingImportException.class);
        verifyNoInteractions(openings, audit);
        verify(movements, never()).saveAndFlush(any());
    }

    @Test
    void mandatoryAuditFailureIsPropagated() {
        doThrow(new IllegalStateException("audit failed")).when(audit)
                .record(any(), any(), any(), any(), any(), anyMap());
        assertThatThrownBy(() -> service.reverseInventory(openingId, LocalDate.now(), "Geçerli düzeltme nedeni"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("audit failed");
    }
}
