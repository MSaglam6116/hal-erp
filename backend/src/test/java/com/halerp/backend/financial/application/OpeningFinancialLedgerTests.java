package com.halerp.backend.financial.application;

import com.halerp.backend.financial.domain.*;import com.halerp.backend.financial.persistence.FinancialMovementRepository;import com.halerp.backend.financial.persistence.FinancialAccountStore;import com.halerp.backend.organization.domain.Organization;
import org.junit.jupiter.api.*;import org.mockito.*;import org.springframework.dao.DataIntegrityViolationException;
import java.math.BigDecimal;import java.time.LocalDate;import java.util.UUID;
import static org.assertj.core.api.Assertions.*;import static org.mockito.Mockito.*;

class OpeningFinancialLedgerTests{
 @Mock FinancialAccountStore accounts;@Mock FinancialMovementRepository movements;AutoCloseable mocks;FinancialLedgerService service;UUID org,party;FinancialAccount account;
 @BeforeEach void setup(){mocks=MockitoAnnotations.openMocks(this);service=new FinancialLedgerService(accounts,movements);org=UUID.randomUUID();party=UUID.randomUUID();account=mock(FinancialAccount.class);Organization organization=mock(Organization.class);when(organization.getId()).thenReturn(org);when(account.getOrganization()).thenReturn(organization);when(account.getPartyType()).thenReturn(FinancialPartyType.CUSTOMER);when(account.getPartyId()).thenReturn(party);when(accounts.getOrCreate(org,FinancialPartyType.CUSTOMER,party)).thenReturn(account);when(movements.saveAndFlush(any())).thenAnswer(x->x.getArgument(0));}
 @AfterEach void close()throws Exception{mocks.close();}
 @Test void customerOpeningSupportsReceivableAndCreditWithoutFakeDocument(){
  var positive=service.recordMovement(org,FinancialPartyType.CUSTOMER,party,FinancialMovementType.CUSTOMER_OPENING_BALANCE,new BigDecimal("125.50"),LocalDate.now(),"IMPORT_ROW",UUID.randomUUID(),"adoption");
  var negative=service.recordMovement(org,FinancialPartyType.CUSTOMER,party,FinancialMovementType.CUSTOMER_OPENING_BALANCE,new BigDecimal("-25.00"),LocalDate.now(),"IMPORT_ROW",UUID.randomUUID(),"adoption");
  assertThat(positive.getAmount()).isEqualByComparingTo("125.50");assertThat(negative.getAmount()).isEqualByComparingTo("-25.00");assertThat(positive.getReferenceType()).isEqualTo("IMPORT_ROW");
 }
 @Test void zeroAndDuplicateProvenanceAreRejected(){
  assertThatThrownBy(()->service.recordMovement(org,FinancialPartyType.CUSTOMER,party,FinancialMovementType.CUSTOMER_OPENING_BALANCE,BigDecimal.ZERO,LocalDate.now(),"IMPORT_ROW",UUID.randomUUID(),"x")).isInstanceOf(FinancialAmountException.class);
  when(movements.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("unique"));
  assertThatThrownBy(()->service.recordMovement(org,FinancialPartyType.CUSTOMER,party,FinancialMovementType.CUSTOMER_OPENING_BALANCE,BigDecimal.ONE,LocalDate.now(),"IMPORT_ROW",UUID.randomUUID(),"x")).isInstanceOf(DuplicateFinancialMovementException.class);
 }
}
