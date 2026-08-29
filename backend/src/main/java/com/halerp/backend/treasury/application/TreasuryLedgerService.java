package com.halerp.backend.treasury.application;
import com.halerp.backend.treasury.domain.*; import com.halerp.backend.treasury.persistence.*; import com.halerp.backend.shared.security.CurrentUser; import com.halerp.backend.user.domain.AppUser; import jakarta.persistence.EntityManager; import org.springframework.dao.DataIntegrityViolationException; import org.springframework.stereotype.Service; import org.springframework.transaction.annotation.*; import java.math.*; import java.time.LocalDate; import java.util.UUID;
@Service public class TreasuryLedgerService {
 private final TreasuryAccountRepository accounts; private final TreasuryMovementRepository movements; private final CurrentUser currentUser; private final EntityManager em;
 public TreasuryLedgerService(TreasuryAccountRepository a,TreasuryMovementRepository m,CurrentUser c,EntityManager e){accounts=a;movements=m;currentUser=c;em=e;}
 @Transactional(propagation=Propagation.MANDATORY)
 public TreasuryMovement record(UUID accountId,TreasuryMovementType type,BigDecimal amount,LocalDate date,TreasuryReferenceType referenceType,UUID referenceId,String description){
  TreasuryAccount account=accounts.findByIdForUpdate(accountId).orElseThrow(()->new TreasuryNotFoundException(accountId));
  if(!account.getOrganization().getId().equals(currentUser.organizationId())) throw new TreasuryTenantBoundaryException();
  if(!account.isActive()) throw new TreasuryConflictException("Inactive Treasury account cannot receive movements");
  BigDecimal normalized=amount.setScale(2,RoundingMode.HALF_UP); if(normalized.signum()==0||normalized.precision()-normalized.scale()>17) throw new TreasuryConflictException("Treasury movement amount is invalid");
  validateSign(type,normalized); AppUser actor=em.getReference(AppUser.class,currentUser.userId());
  try{return movements.saveAndFlush(new TreasuryMovement(account,account.getBranch(),type,normalized,date,referenceType,referenceId,trim(description),actor));}catch(DataIntegrityViolationException e){throw new TreasuryConflictException("Treasury movement already exists");}
 }
 private static void validateSign(TreasuryMovementType type,BigDecimal amount){boolean positive=type==TreasuryMovementType.CUSTOMER_COLLECTION||type==TreasuryMovementType.PRODUCER_PAYMENT_REVERSAL||type==TreasuryMovementType.OPENING_BALANCE;if((positive&&amount.signum()<0)||(!positive&&amount.signum()>0))throw new TreasuryConflictException("Treasury amount sign does not match movement type");}
 private static String trim(String s){return s==null||s.isBlank()?null:s.trim();}
}
