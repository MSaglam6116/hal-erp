package com.halerp.backend.hks.domain;

import com.halerp.backend.organization.domain.*;
import com.halerp.backend.user.domain.AppUser;
import org.junit.jupiter.api.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class InboundShipmentDomainTests {
    private Organization organization;
    private HksAccount account;
    private Branch branch;
    private AppUser actor;

    @BeforeEach
    void setUp() {
        UUID organizationId = UUID.randomUUID();
        organization = mock(Organization.class);
        account = mock(HksAccount.class);
        branch = mock(Branch.class);
        Company company = mock(Company.class);
        actor = mock(AppUser.class);
        when(organization.getId()).thenReturn(organizationId);
        when(account.getOrganization()).thenReturn(organization);
        when(branch.getCompany()).thenReturn(company);
        when(company.getOrganization()).thenReturn(organization);
    }

    @Test
    void fullAcceptanceKeepsDeclaredEvidenceAndHasNoDiscrepancy() {
        InboundShipmentLine line = line("500.000");
        line.verify(new BigDecimal("520"), new BigDecimal("20"), null,
                new BigDecimal("500"), null, null, null, actor, Instant.now());

        assertAll(
                () -> assertEquals(new BigDecimal("500.000"), line.getDeclaredQuantity()),
                () -> assertEquals(new BigDecimal("500.000"), line.getAcceptedQuantity()),
                () -> assertEquals(new BigDecimal("0.000"), line.getDiscrepancyQuantity()),
                () -> assertEquals(new BigDecimal("500.000"), line.getMeasuredNetWeight()));
    }

    @Test
    void fiveHundredDeclaredAndFourNinetyTwoAcceptedRecordsEightShortage() {
        InboundShipmentLine line = line("500.000");
        line.verify(null, null, new BigDecimal("492"), new BigDecimal("492"), BigDecimal.ZERO,
                InboundDiscrepancyReason.SHORTAGE, "Physical count", actor, Instant.now());

        assertAll(
                () -> assertEquals(new BigDecimal("500.000"), line.getDeclaredQuantity()),
                () -> assertEquals(new BigDecimal("492.000"), line.getAcceptedQuantity()),
                () -> assertEquals(new BigDecimal("8.000"), line.getMissingQuantity()),
                () -> assertEquals(new BigDecimal("8.000"), line.getDiscrepancyQuantity()),
                () -> assertEquals(InboundVerificationStatus.VERIFIED, line.getVerificationStatus()));
    }

    @Test
    void zeroAcceptanceAndFullRejectionAreSupported() {
        InboundShipmentLine line = line("500.000");
        line.verify(null, null, BigDecimal.ZERO, BigDecimal.ZERO, new BigDecimal("500"),
                InboundDiscrepancyReason.REJECTED, "Rejected at gate", actor, Instant.now());

        assertAll(
                () -> assertEquals(new BigDecimal("0.000"), line.getAcceptedQuantity()),
                () -> assertEquals(new BigDecimal("500.000"), line.getRejectedQuantity()),
                () -> assertEquals(new BigDecimal("0.000"), line.getMissingQuantity()),
                () -> assertEquals(new BigDecimal("500.000"), line.getDiscrepancyQuantity()));
    }

    @Test
    void excessAcceptanceIsRecordedSeparately() {
        InboundShipmentLine line = line("500.000");
        line.verify(null, null, null, new BigDecimal("503.125"), null,
                InboundDiscrepancyReason.EXCESS, null, actor, Instant.now());
        assertEquals(new BigDecimal("3.125"), line.getExcessQuantity());
        assertEquals(new BigDecimal("3.125"), line.getDiscrepancyQuantity());
    }

    @Test
    void damagedQuantityDoesNotBecomeMissingQuantity() {
        InboundShipmentLine line = line("500.000");
        line.verify(null, null, null, new BigDecimal("492"), new BigDecimal("8"),
                InboundDiscrepancyReason.DAMAGED, null, actor, Instant.now());
        assertEquals(new BigDecimal("0.000"), line.getMissingQuantity());
        assertEquals(new BigDecimal("8.000"), line.getRejectedQuantity());
    }

    @Test
    void localQuantitiesUseExactThreeDecimalPrecision() {
        InboundShipmentLine line = line("1.234");
        line.verify(null, null, null, new BigDecimal("1.234"), null, null, null, actor, Instant.now());
        assertEquals("1.234", line.getAcceptedQuantity().toPlainString());
        assertThrows(IllegalArgumentException.class, () -> line("1.000").verify(null, null, null,
                new BigDecimal("1.0001"), null, null, null, actor, Instant.now()));
    }

    @Test
    void higherPrecisionRemoteEvidenceIsNotSilentlyRounded() {
        InboundShipmentLine line = line("1.2345");
        assertThrows(ArithmeticException.class, () -> line.verify(null, null, null,
                new BigDecimal("1.234"), null, InboundDiscrepancyReason.OTHER, null, actor, Instant.now()));
        assertEquals(new BigDecimal("1.2345"), line.getDeclaredQuantity());
    }

    @Test
    void remoteChangeAfterVerificationForcesExplicitReview() {
        InboundShipmentDraft draft = draft(false);
        draft.setWorkflowStatus(InboundShipmentStatus.READY_FOR_VERIFICATION);
        draft.markVerified(actor, Instant.now());
        draft.markRemoteChanged();
        assertEquals(InboundShipmentStatus.REQUIRES_REVIEW, draft.getStatus());
        assertTrue(draft.isRemoteChangedAfterVerification());
        draft.acknowledgeRemoteChange();
        assertFalse(draft.isRemoteChangedAfterVerification());
    }

    @Test
    void ambiguousGroupingStartsInReview() {
        assertEquals(InboundShipmentStatus.REQUIRES_REVIEW, draft(true).getStatus());
    }

    @Test
    void conversionIsExplicitAndTerminal() {
        InboundShipmentDraft draft = draft(false);
        draft.markVerified(actor, Instant.now());
        UUID receiptId = UUID.randomUUID();
        draft.convert(InboundReceiptType.PURCHASE, receiptId, actor, Instant.now());
        assertEquals(InboundShipmentStatus.CONVERTED, draft.getStatus());
        assertEquals(receiptId, draft.getConvertedGoodsReceiptId());
        assertThrows(IllegalStateException.class, () -> draft.cancel(actor, Instant.now(), "No longer needed"));
    }

    private InboundShipmentLine line(String declared) {
        InboundShipmentDraft draft = draft(false);
        HksIncomingObservation observation = new HksIncomingObservation(organization, account,
                "BildirimServisBildirimciyeYapilanBildirimListesi", "UID:synthetic|K:100", "a".repeat(64),
                1, null, facts(new BigDecimal(declared)), Instant.parse("2026-09-21T10:00:00Z"), actor);
        return new InboundShipmentLine(draft, observation, "K:100");
    }

    private InboundShipmentDraft draft(boolean ambiguous) {
        return new InboundShipmentDraft(organization, account, branch, "synthetic-group",
                "SYNTHETIC-PLATE", "SYNTHETIC-DOC", "2026-09-21T10:00:00", "Synthetic sender",
                ambiguous, actor);
    }

    private static HksIncomingObservation.RemoteFacts facts(BigDecimal quantity) {
        return new HksIncomingObservation.RemoteFacts("synthetic-uid", "100", "2026-09-21T10:00:00",
                "SYNTHETIC-PLATE", "SYNTHETIC-DOC", null, null, "Synthetic sender", null,
                "Synthetic producer", null, null, "WORK-1", "P-1", "V-1", "Product", "Variety",
                "UNIT-KG", "KG", null, null, null, null, null, null, quantity, null, null);
    }
}
