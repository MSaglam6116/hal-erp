package com.halerp.backend.inventory.domain;

import com.halerp.backend.consignment.domain.*;
import com.halerp.backend.organization.domain.*;
import com.halerp.backend.product.domain.Product;
import com.halerp.backend.receiving.domain.*;
import com.halerp.backend.shared.domain.UnitOfMeasure;
import jakarta.persistence.Column;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class LotAcquisitionTypeTests {
    @Test void goodsReceiptAndConsignmentLotsHaveDistinctImmutableProvenance() throws Exception {
        GoodsReceipt purchase = mock(GoodsReceipt.class);
        GoodsReceiptItem purchaseItem = mock(GoodsReceiptItem.class);
        stubPurchase(purchase, purchaseItem);
        Lot purchaseLot = new Lot(purchase, purchaseItem, null, Instant.now());
        assertThat(purchaseLot.getOriginType()).isEqualTo(LotOriginType.GOODS_RECEIPT);
        assertThat(purchaseLot.getAcquisitionType()).isEqualTo(LotAcquisitionType.PURCHASE);

        ConsignmentReceipt consignment = mock(ConsignmentReceipt.class);
        ConsignmentReceiptItem consignmentItem = mock(ConsignmentReceiptItem.class);
        stubConsignment(consignment, consignmentItem);
        Lot consignmentLot = new Lot(consignment, consignmentItem, null, Instant.now());
        assertThat(consignmentLot.getOriginType()).isEqualTo(LotOriginType.CONSIGNMENT_RECEIPT);
        assertThat(consignmentLot.getAcquisitionType()).isEqualTo(LotAcquisitionType.CONSIGNMENT);

        var field = Lot.class.getDeclaredField("acquisitionType");
        assertThat(field.getAnnotation(Column.class).updatable()).isFalse();
        assertThat(Lot.class.getMethods()).extracting(java.lang.reflect.Method::getName)
                .doesNotContain("setAcquisitionType");
    }

    @Test void stockTransferPreservesSourceEconomicProvenance() {
        StockTransfer transfer = mock(StockTransfer.class); StockTransferItem item = mock(StockTransferItem.class);
        Lot source = mock(Lot.class); Organization organization = mock(Organization.class);
        Branch destination = mock(Branch.class); Company company = mock(Company.class); Product product = mock(Product.class);
        when(transfer.getOrganization()).thenReturn(organization); when(transfer.getDestinationBranch()).thenReturn(destination);
        when(destination.getCompany()).thenReturn(company); when(item.getProduct()).thenReturn(product);
        when(item.getUnit()).thenReturn(UnitOfMeasure.KG); when(source.getAcquisitionType()).thenReturn(LotAcquisitionType.CONSIGNMENT);
        Lot destinationLot = new Lot(transfer, item, source, BigDecimal.ONE, null, Instant.now());
        assertThat(destinationLot.getAcquisitionType()).isEqualTo(LotAcquisitionType.CONSIGNMENT);
    }

    private static void stubPurchase(GoodsReceipt receipt, GoodsReceiptItem item) {
        when(receipt.getOrganization()).thenReturn(mock(Organization.class)); when(receipt.getCompany()).thenReturn(mock(Company.class));
        when(receipt.getBranch()).thenReturn(mock(Branch.class)); when(item.getProduct()).thenReturn(mock(Product.class));
        when(item.getQuantity()).thenReturn(BigDecimal.ONE); when(item.getUnit()).thenReturn(UnitOfMeasure.KG);
    }
    private static void stubConsignment(ConsignmentReceipt receipt, ConsignmentReceiptItem item) {
        when(receipt.getOrganization()).thenReturn(mock(Organization.class)); when(receipt.getCompany()).thenReturn(mock(Company.class));
        when(receipt.getBranch()).thenReturn(mock(Branch.class)); when(item.getProduct()).thenReturn(mock(Product.class));
        when(item.getQuantity()).thenReturn(BigDecimal.ONE); when(item.getUnit()).thenReturn(UnitOfMeasure.KG);
    }
}
