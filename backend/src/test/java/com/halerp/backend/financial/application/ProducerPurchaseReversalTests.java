package com.halerp.backend.financial.application;

import com.halerp.backend.financial.domain.*;
import com.halerp.backend.financial.persistence.*;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class ProducerPurchaseReversalTests {
    @Test
    void reversesExactOriginalPurchaseAndPreservesOriginalLink() {
        FinancialAccountStore accountStore = mock(FinancialAccountStore.class);
        FinancialMovementRepository repository = mock(FinancialMovementRepository.class);
        FinancialLedgerService service = new FinancialLedgerService(accountStore, repository);
        UUID organizationId = UUID.randomUUID(); UUID producerId = UUID.randomUUID(); UUID receiptId = UUID.randomUUID();
        FinancialMovement original = mock(FinancialMovement.class); FinancialAccount account = mock(FinancialAccount.class);
        var organization = mock(com.halerp.backend.organization.domain.Organization.class);
        when(repository.findByMovementTypeAndReferenceTypeAndReferenceId(
                FinancialMovementType.PRODUCER_PURCHASE, "GOODS_RECEIPT", receiptId)).thenReturn(Optional.of(original));
        when(original.getId()).thenReturn(UUID.randomUUID()); when(original.getAmount()).thenReturn(new BigDecimal("190.00"));
        when(original.getFinancialAccount()).thenReturn(account); when(account.getOrganization()).thenReturn(organization);
        when(organization.getId()).thenReturn(organizationId); when(account.getPartyType()).thenReturn(FinancialPartyType.PRODUCER);
        when(account.getPartyId()).thenReturn(producerId); when(repository.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));

        service.reverseMovement(organizationId, FinancialPartyType.PRODUCER, producerId,
                FinancialMovementType.PRODUCER_PURCHASE, FinancialMovementType.PRODUCER_PURCHASE_REVERSAL,
                "GOODS_RECEIPT", receiptId, LocalDate.of(2026, 8, 28), "reversal");

        ArgumentCaptor<FinancialMovement> captor = ArgumentCaptor.forClass(FinancialMovement.class);
        verify(repository).saveAndFlush(captor.capture());
        assertThat(captor.getValue().getMovementType()).isEqualTo(FinancialMovementType.PRODUCER_PURCHASE_REVERSAL);
        assertThat(captor.getValue().getAmount()).isEqualByComparingTo("-190.00");
        assertThat(captor.getValue().getReversalOfMovement()).isSameAs(original);
        verify(repository, never()).delete(any());
    }
}
