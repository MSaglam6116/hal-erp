package com.halerp.backend.treasury.application;
import com.halerp.backend.financial.domain.PaymentMethod; import com.halerp.backend.treasury.domain.*; import com.halerp.backend.treasury.persistence.*; import com.halerp.backend.shared.security.CurrentUser; import com.halerp.backend.user.domain.AppUser; import jakarta.persistence.EntityManager; import org.springframework.dao.DataIntegrityViolationException; import org.springframework.stereotype.Service; import org.springframework.transaction.annotation.*; import java.math.*; import java.time.LocalDate; import java.util.*;
@Service public class TreasuryLedgerService {
 private final TreasuryAccountRepository accounts; private final TreasuryMovementRepository movements; private final CurrentUser currentUser; private final EntityManager em;
 public TreasuryLedgerService(TreasuryAccountRepository a,TreasuryMovementRepository m,CurrentUser c,EntityManager e){accounts=a;movements=m;currentUser=c;em=e;}
 @Transactional(propagation=Propagation.MANDATORY)
 public TreasuryMovement record(UUID accountId,TreasuryMovementType type,BigDecimal amount,LocalDate date,TreasuryReferenceType referenceType,UUID referenceId,String description){
  TreasuryAccount account=accounts.findByIdForUpdate(accountId).orElseThrow(()->new TreasuryNotFoundException(accountId));
  validateTenantAndActive(account); return save(account,type,amount,date,referenceType,referenceId,description);
 }
 @Transactional(propagation=Propagation.MANDATORY)
 public TreasuryAccount requireBusinessAccount(UUID accountId,UUID transactionBranchId,PaymentMethod paymentMethod){
  TreasuryAccount account=accounts.findByIdForUpdate(accountId).orElseThrow(()->new TreasuryNotFoundException(accountId));validateTenantAndActive(account);validateScopeAndMethod(account,transactionBranchId,paymentMethod);return account;
 }
 @Transactional(propagation=Propagation.MANDATORY)
 public TreasuryMovement recordBusinessMovement(UUID accountId,UUID transactionBranchId,PaymentMethod paymentMethod,TreasuryMovementType type,BigDecimal amount,LocalDate date,TreasuryReferenceType referenceType,UUID referenceId,String description){
  TreasuryAccount account=accounts.findByIdForUpdate(accountId).orElseThrow(()->new TreasuryNotFoundException(accountId));
  validateTenantAndActive(account);
  validateScopeAndMethod(account,transactionBranchId,paymentMethod);
  BigDecimal normalized=normalize(amount); validateSign(type,normalized);
  if(normalized.signum()<0&&movements.calculateBalance(accountId).compareTo(normalized.abs())<0) throw new TreasuryConflictException("Seçilen Treasury hesabında yeterli bakiye bulunmuyor.");
  return saveNormalized(account,type,normalized,date,referenceType,referenceId,description);
 }
 public static TreasuryAccountType compatibleType(PaymentMethod method){return switch(Objects.requireNonNull(method)){case CASH->TreasuryAccountType.CASH;case BANK_TRANSFER->TreasuryAccountType.BANK;case CREDIT_CARD->TreasuryAccountType.POS;case OTHER->TreasuryAccountType.OTHER;};}
 private static void validateScopeAndMethod(TreasuryAccount account,UUID branchId,PaymentMethod method){if(account.getBranch()!=null&&!account.getBranch().getId().equals(branchId))throw new TreasuryConflictException("Seçilen Treasury hesabı işlem şubesiyle uyumlu değil.");if(account.getAccountType()!=compatibleType(method))throw new TreasuryConflictException("Ödeme yöntemi seçilen Treasury hesabı türüyle uyumlu değil.");}
 private void validateTenantAndActive(TreasuryAccount account){if(!account.getOrganization().getId().equals(currentUser.organizationId()))throw new TreasuryTenantBoundaryException();if(!account.isActive())throw new TreasuryConflictException("Seçilen Treasury hesabı aktif değil.");}
 private TreasuryMovement save(TreasuryAccount account,TreasuryMovementType type,BigDecimal amount,LocalDate date,TreasuryReferenceType referenceType,UUID referenceId,String description){BigDecimal normalized=normalize(amount);validateSign(type,normalized);return saveNormalized(account,type,normalized,date,referenceType,referenceId,description);}
 @Transactional(propagation=Propagation.MANDATORY) public TreasuryMovement recordLocked(TreasuryAccount account,TreasuryMovementType type,BigDecimal amount,LocalDate date,TreasuryReferenceType referenceType,UUID referenceId,String description){validateTenantAndActive(account);return save(account,type,amount,date,referenceType,referenceId,description);}
 private TreasuryMovement saveNormalized(TreasuryAccount account,TreasuryMovementType type,BigDecimal normalized,LocalDate date,TreasuryReferenceType referenceType,UUID referenceId,String description){AppUser actor=em.getReference(AppUser.class,currentUser.userId());
  try{return movements.saveAndFlush(new TreasuryMovement(account,account.getBranch(),type,normalized,date,referenceType,referenceId,trim(description),actor));}catch(DataIntegrityViolationException e){throw new TreasuryConflictException("Bu kasa / hesap hareketi zaten kaydedilmiş.");}
 }
 private static BigDecimal normalize(BigDecimal amount){BigDecimal normalized=amount.setScale(2,RoundingMode.HALF_UP);if(normalized.signum()==0||normalized.precision()-normalized.scale()>17)throw new TreasuryConflictException("Kasa / hesap hareket tutarı geçersiz.");return normalized;}
 private static void validateSign(TreasuryMovementType type,BigDecimal amount){boolean positive=type==TreasuryMovementType.CUSTOMER_COLLECTION||type==TreasuryMovementType.PRODUCER_PAYMENT_REVERSAL||type==TreasuryMovementType.OPENING_BALANCE||type==TreasuryMovementType.TREASURY_TRANSFER_IN||type==TreasuryMovementType.TREASURY_TRANSFER_OUT_REVERSAL;if((positive&&amount.signum()<0)||(!positive&&amount.signum()>0))throw new TreasuryConflictException("Kasa / hesap hareketinin tutar yönü işlem türüyle uyuşmuyor.");}
 private static String trim(String s){return s==null||s.isBlank()?null:s.trim();}
}
