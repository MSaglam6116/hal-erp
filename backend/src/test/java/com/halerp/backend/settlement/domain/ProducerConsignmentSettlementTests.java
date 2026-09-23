package com.halerp.backend.settlement.domain;

import com.halerp.backend.organization.domain.Branch;
import com.halerp.backend.organization.domain.Company;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.producer.domain.Producer;
import com.halerp.backend.user.domain.AppUser;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class ProducerConsignmentSettlementTests {
    private final UUID organizationId = UUID.randomUUID();
    private final Organization organization = mock(Organization.class);
    private final Company company = mock(Company.class);
    private final Branch branch = mock(Branch.class);
    private final Producer producer = mock(Producer.class);
    private final AppUser actor = mock(AppUser.class);

    {
        when(organization.getId()).thenReturn(organizationId);
        when(company.getOrganization()).thenReturn(organization);
        when(branch.getCompany()).thenReturn(company);
        when(producer.getOrganization()).thenReturn(organization);
    }

    @Test void constructorRejectsBothCommissionRateAndFixedAmount() {
        assertThatThrownBy(() -> settlement(new BigDecimal("10"), new BigDecimal("5.00")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test void constructorRejectsAnOutOfRangeCommissionRate() {
        assertThatThrownBy(() -> settlement(new BigDecimal("101"), null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> settlement(new BigDecimal("-1"), null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test void constructorRejectsTenantMismatch() {
        Organization other = mock(Organization.class);
        when(other.getId()).thenReturn(UUID.randomUUID());
        Producer otherProducer = mock(Producer.class);
        when(otherProducer.getOrganization()).thenReturn(other);
        assertThatThrownBy(() -> new ProducerConsignmentSettlement(organization, company, branch, otherProducer,
                LocalDate.now(), new BigDecimal("10"), null, null, actor)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test void newSettlementStartsAtZeroAndDraft() {
        ProducerConsignmentSettlement settlement = settlement(new BigDecimal("10"), null);
        assertThat(settlement.getStatus()).isEqualTo(ProducerSettlementStatus.DRAFT);
        assertThat(settlement.getGrossProceedsAmount()).isEqualByComparingTo("0.00");
        assertThat(settlement.getNetPayableAmount()).isEqualByComparingTo("0.00");
    }

    @Test void applyCalculationRejectsWhenNotDraft() {
        ProducerConsignmentSettlement settlement = confirmedSettlement();
        assertThatThrownBy(() -> settlement.applyCalculation(BigDecimal.TEN, BigDecimal.ONE, BigDecimal.ZERO))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test void confirmRejectsWhenGrossProceedsAreZero() {
        ProducerConsignmentSettlement settlement = settlement(new BigDecimal("10"), null);
        assertThatThrownBy(() -> settlement.confirm(actor, Instant.now())).isInstanceOf(IllegalStateException.class);
    }

    @Test void confirmRejectsWhenNetPayableIsZeroOrNegative() {
        ProducerConsignmentSettlement settlement = settlement(null, new BigDecimal("1000.00"));
        settlement.applyCalculation(new BigDecimal("500.00"), new BigDecimal("1000.00"), BigDecimal.ZERO);
        assertThatThrownBy(() -> settlement.confirm(actor, Instant.now())).isInstanceOf(IllegalStateException.class);
    }

    @Test void confirmSucceedsWithPositiveNetPayable() {
        ProducerConsignmentSettlement settlement = settlement(new BigDecimal("10"), null);
        settlement.applyCalculation(new BigDecimal("1000.00"), new BigDecimal("100.00"), new BigDecimal("50.00"));
        Instant now = Instant.now();

        settlement.confirm(actor, now);

        assertThat(settlement.getStatus()).isEqualTo(ProducerSettlementStatus.CONFIRMED);
        assertThat(settlement.getNetPayableAmount()).isEqualByComparingTo("850.00");
        assertThat(settlement.getConfirmedAt()).isEqualTo(now);
    }

    @Test void reverseIsIdempotentAndRequiresAReason() {
        ProducerConsignmentSettlement settlement = confirmedSettlement();
        Instant now = Instant.now();

        settlement.reverse(actor, now, "correction");
        settlement.reverse(actor, now.plusSeconds(10), "a different later reason");

        assertThat(settlement.getStatus()).isEqualTo(ProducerSettlementStatus.REVERSED);
        assertThat(settlement.getReversalReason()).isEqualTo("correction");
        assertThatThrownBy(() -> confirmedSettlement().reverse(actor, now, " ")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test void reverseRejectsADraftSettlement() {
        ProducerConsignmentSettlement settlement = settlement(new BigDecimal("10"), null);
        assertThatThrownBy(() -> settlement.reverse(actor, Instant.now(), "x")).isInstanceOf(IllegalStateException.class);
    }

    @Test void flagNeedsReviewIsIdempotentAndOnlyFromConfirmed() {
        ProducerConsignmentSettlement draft = settlement(new BigDecimal("10"), null);
        assertThatThrownBy(() -> draft.flagNeedsReview("uncertain", Instant.now())).isInstanceOf(IllegalStateException.class);

        ProducerConsignmentSettlement settlement = confirmedSettlement();
        Instant now = Instant.now();
        settlement.flagNeedsReview("sale cancelled", now);
        settlement.flagNeedsReview("a different reason", now.plusSeconds(5));

        assertThat(settlement.getStatus()).isEqualTo(ProducerSettlementStatus.NEEDS_REVIEW);
        assertThat(settlement.getReviewReason()).isEqualTo("sale cancelled");
    }

    @Test void reverseIsAllowedFromNeedsReview() {
        ProducerConsignmentSettlement settlement = confirmedSettlement();
        settlement.flagNeedsReview("sale cancelled", Instant.now());

        settlement.reverse(actor, Instant.now(), "fully compensating after review");

        assertThat(settlement.getStatus()).isEqualTo(ProducerSettlementStatus.REVERSED);
    }

    private ProducerConsignmentSettlement settlement(BigDecimal ratePercent, BigDecimal fixedAmount) {
        return new ProducerConsignmentSettlement(organization, company, branch, producer, LocalDate.now(),
                ratePercent, fixedAmount, "notes", actor);
    }

    private ProducerConsignmentSettlement confirmedSettlement() {
        ProducerConsignmentSettlement settlement = settlement(new BigDecimal("10"), null);
        settlement.applyCalculation(new BigDecimal("1000.00"), new BigDecimal("100.00"), BigDecimal.ZERO);
        settlement.confirm(actor, Instant.now());
        return settlement;
    }
}
