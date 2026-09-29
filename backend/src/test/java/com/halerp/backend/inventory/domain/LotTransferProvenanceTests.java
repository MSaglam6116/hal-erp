package com.halerp.backend.inventory.domain;

import com.halerp.backend.organization.domain.*;
import com.halerp.backend.producer.domain.Producer;
import com.halerp.backend.product.domain.Product;
import com.halerp.backend.shared.domain.UnitOfMeasure;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class LotTransferProvenanceTests {
    private final UUID organizationId = UUID.randomUUID();
    private final UUID productId = UUID.randomUUID();
    private final Organization organization = mock(Organization.class);
    private final Company company = mock(Company.class);
    private final Branch destinationBranch = mock(Branch.class);
    private final Product product = mock(Product.class);
    private final Producer producer = producer(UUID.randomUUID());
    private final StockTransfer transfer = mock(StockTransfer.class);
    private final StockTransferItem item = mock(StockTransferItem.class);

    LotTransferProvenanceTests() {
        when(organization.getId()).thenReturn(organizationId);
        when(company.getOrganization()).thenReturn(organization);
        when(destinationBranch.getCompany()).thenReturn(company);
        when(product.getId()).thenReturn(productId);
        when(transfer.getOrganization()).thenReturn(organization);
        when(transfer.getDestinationBranch()).thenReturn(destinationBranch);
        when(item.getProduct()).thenReturn(product);
        when(item.getUnit()).thenReturn(UnitOfMeasure.KG);
    }

    @Test void directSplitAndChainedConsignmentTransfersPreserveOneProducerAndImmediateSource() {
        Lot root = source(LotOriginType.CONSIGNMENT_RECEIPT, LotAcquisitionType.CONSIGNMENT, producer, null);

        Lot splitA = transferred(root);
        Lot splitB = transferred(root);
        Lot chained = transferred(splitA);

        assertThat(splitA.getProducer()).isSameAs(producer);
        assertThat(splitB.getProducer()).isSameAs(producer);
        assertThat(chained.getProducer()).isSameAs(producer);
        assertThat(chained.getSourceLot()).isSameAs(splitA);
        assertThat(splitA.getSourceLot()).isSameAs(root);
        assertThat(chained.getAcquisitionType()).isEqualTo(LotAcquisitionType.CONSIGNMENT);
    }

    @Test void purchaseTransferNeverBecomesSettlementEligibleEvenWhenReceiptHasAProducer() {
        Lot purchase = source(LotOriginType.GOODS_RECEIPT, LotAcquisitionType.PURCHASE, producer, null);
        Lot destination = transferred(purchase);
        assertThat(destination.getProducer()).isNull();
        assertThat(destination.getAcquisitionType()).isEqualTo(LotAcquisitionType.PURCHASE);
    }

    @Test void foreignBrokenCyclicOrAmbiguousConsignmentAncestryFailsClosed() {
        Organization foreign = mock(Organization.class);
        when(foreign.getId()).thenReturn(UUID.randomUUID());
        Lot foreignRoot = source(LotOriginType.CONSIGNMENT_RECEIPT, LotAcquisitionType.CONSIGNMENT, producer, null);
        when(foreignRoot.getOrganization()).thenReturn(foreign);
        assertThatThrownBy(() -> transferred(foreignRoot)).isInstanceOf(IllegalArgumentException.class);

        Lot broken = source(LotOriginType.STOCK_TRANSFER, LotAcquisitionType.CONSIGNMENT, null, null);
        assertThatThrownBy(() -> transferred(broken)).isInstanceOf(IllegalArgumentException.class);

        Lot cyclicA = source(LotOriginType.STOCK_TRANSFER, LotAcquisitionType.CONSIGNMENT, null, null);
        Lot cyclicB = source(LotOriginType.STOCK_TRANSFER, LotAcquisitionType.CONSIGNMENT, null, cyclicA);
        when(cyclicA.getSourceLot()).thenReturn(cyclicB);
        assertThatThrownBy(() -> transferred(cyclicA)).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("cyclic");

        Producer otherProducer = producer(UUID.randomUUID());
        Lot root = source(LotOriginType.CONSIGNMENT_RECEIPT, LotAcquisitionType.CONSIGNMENT, producer, null);
        Lot ambiguous = source(LotOriginType.STOCK_TRANSFER, LotAcquisitionType.CONSIGNMENT, otherProducer, root);
        assertThatThrownBy(() -> transferred(ambiguous)).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("ambiguous");
    }

    private Lot transferred(Lot source) {
        return new Lot(transfer, item, source, new BigDecimal("2.000"), null, Instant.now());
    }

    private Lot source(LotOriginType origin, LotAcquisitionType acquisition, Producer owner, Lot parent) {
        Lot lot = mock(Lot.class);
        when(lot.getId()).thenReturn(UUID.randomUUID());
        when(lot.getOrganization()).thenReturn(organization);
        when(lot.getProduct()).thenReturn(product);
        when(lot.getOriginType()).thenReturn(origin);
        when(lot.getAcquisitionType()).thenReturn(acquisition);
        when(lot.getProducer()).thenReturn(owner);
        when(lot.getSourceLot()).thenReturn(parent);
        return lot;
    }

    private Producer producer(UUID id) {
        Producer value = mock(Producer.class);
        when(value.getId()).thenReturn(id);
        return value;
    }
}
