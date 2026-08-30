package com.halerp.backend.operational.application;

import com.halerp.backend.inventory.persistence.StockTransferRepository;
import com.halerp.backend.operational.domain.OperationalEntityType;
import com.halerp.backend.receiving.persistence.GoodsReceiptRepository;
import com.halerp.backend.sale.persistence.SaleRepository;
import com.halerp.backend.shared.security.*;
import com.halerp.backend.treasury.persistence.TreasuryAccountRepository;
import com.halerp.backend.user.domain.UserRole;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

@Service
public class OperationalEntityAccessService {
 private final CurrentUser currentUser; private final AccessControlService access;
 private final SaleRepository sales; private final GoodsReceiptRepository receipts; private final StockTransferRepository transfers; private final TreasuryAccountRepository treasury;
 public OperationalEntityAccessService(CurrentUser currentUser,AccessControlService access,SaleRepository sales,GoodsReceiptRepository receipts,StockTransferRepository transfers,TreasuryAccountRepository treasury){this.currentUser=currentUser;this.access=access;this.sales=sales;this.receipts=receipts;this.transfers=transfers;this.treasury=treasury;}
 @Transactional(readOnly=true)
 public OperationalEntityAccess require(OperationalEntityType type,UUID id){
  if(type==null||id==null)throw new InvalidOperationalRequestException("Entity type and id are required together");
  boolean roleAllowed=switch(type){
   case CUSTOMER -> any(UserRole.ORG_ADMIN,UserRole.MANAGER,UserRole.SALES,UserRole.CASHIER);
   case PRODUCER -> any(UserRole.ORG_ADMIN,UserRole.MANAGER,UserRole.RECEIVING,UserRole.CASHIER);
   case SALE -> any(UserRole.ORG_ADMIN,UserRole.MANAGER,UserRole.SALES);
   case GOODS_RECEIPT,STOCK_TRANSFER -> any(UserRole.ORG_ADMIN,UserRole.MANAGER,UserRole.RECEIVING);
   case TREASURY_ACCOUNT -> any(UserRole.ORG_ADMIN,UserRole.MANAGER,UserRole.CASHIER);
   case PRODUCT -> any(UserRole.ORG_ADMIN,UserRole.MANAGER,UserRole.SALES,UserRole.RECEIVING);
  };
  boolean allowed=switch(type){case CUSTOMER->access.customer(id);case PRODUCER->access.producer(id);case PRODUCT->access.product(id);case SALE->access.sale(id);case GOODS_RECEIPT->access.receipt(id);case STOCK_TRANSFER->access.stockTransfer(id);case TREASURY_ACCOUNT->access.treasuryAccount(id);};
  if(!roleAllowed||!allowed)throw new AccessDeniedException("Access denied");
  UUID branch=switch(type){case SALE->sales.findById(id).orElseThrow().getBranch().getId();case GOODS_RECEIPT->receipts.findById(id).orElseThrow().getBranch().getId();case STOCK_TRANSFER->transfers.findById(id).orElseThrow().getSourceBranch().getId();case TREASURY_ACCOUNT->{var account=treasury.findById(id).orElseThrow();yield account.getBranch()==null?null:account.getBranch().getId();}default->null;};
  return new OperationalEntityAccess(branch);
 }
 private boolean any(UserRole...roles){return Arrays.stream(roles).anyMatch(currentUser::hasRole);}
}
