package com.halerp.backend.onboarding.domain;

import com.halerp.backend.inventory.domain.*;import com.halerp.backend.organization.domain.*;import com.halerp.backend.product.domain.Product;import com.halerp.backend.shared.domain.UnitOfMeasure;
import org.junit.jupiter.api.Test;import java.math.BigDecimal;import java.time.Instant;
import static org.assertj.core.api.Assertions.*;import static org.mockito.Mockito.*;

class OpeningInventoryDomainTests{
 @Test void knownAndUnknownCostsRemainDistinctAndMovementIsPositive(){
  OpeningInventoryRecord known=opening(new BigDecimal("18.5000")),unknown=opening(null);Lot knownLot=new Lot(known,"OPN-K",Instant.now()),unknownLot=new Lot(unknown,"OPN-U",Instant.now());
  assertThat(knownLot.getOriginType()).isEqualTo(LotOriginType.OPENING_INVENTORY);assertThat(knownLot.getOpeningUnitCost()).isEqualByComparingTo("18.5000");assertThat(unknownLot.getOpeningUnitCost()).isNull();
  InventoryMovement movement=new InventoryMovement(knownLot,InventoryMovementType.OPENING_INVENTORY,new BigDecimal("5.000"),"OPENING_INVENTORY",java.util.UUID.randomUUID(),Instant.now());assertThat(movement.getQuantity()).isPositive();
  assertThatThrownBy(()->new InventoryMovement(knownLot,InventoryMovementType.OPENING_INVENTORY,new BigDecimal("-1"),"OPENING_INVENTORY",java.util.UUID.randomUUID(),Instant.now())).isInstanceOf(IllegalArgumentException.class);
 }
 private static OpeningInventoryRecord opening(BigDecimal cost){OpeningInventoryRecord value=mock(OpeningInventoryRecord.class);Branch branch=mock(Branch.class);Company company=mock(Company.class);when(value.getOrganization()).thenReturn(mock(Organization.class));when(value.getCompany()).thenReturn(company);when(value.getBranch()).thenReturn(branch);when(value.getProduct()).thenReturn(mock(Product.class));when(value.getQuantity()).thenReturn(new BigDecimal("5.000"));when(value.getUnit()).thenReturn(UnitOfMeasure.KG);when(value.getUnitCost()).thenReturn(cost);return value;}
}
