package com.halerp.backend.onboarding.application;

import com.halerp.backend.customer.domain.Customer;
import com.halerp.backend.customer.persistence.CustomerRepository;
import com.halerp.backend.onboarding.domain.*;
import com.halerp.backend.organization.persistence.BranchRepository;
import com.halerp.backend.producer.persistence.ProducerRepository;
import com.halerp.backend.product.persistence.ProductRepository;
import org.junit.jupiter.api.*;
import org.mockito.*;
import java.math.BigDecimal;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class ImportRowValidatorTests {
    @Mock CustomerRepository customers;@Mock ProducerRepository producers;@Mock ProductRepository products;@Mock BranchRepository branches;
    AutoCloseable mocks;ImportRowValidator validator;UUID org;
    @BeforeEach void setup(){mocks=MockitoAnnotations.openMocks(this);validator=new ImportRowValidator(customers,producers,products,branches);org=UUID.randomUUID();}
    @AfterEach void close()throws Exception{mocks.close();}
    @Test void exactCustomerIdentityMatchesOnlyInsideRequestedTenant(){
        Customer customer=mock(Customer.class);UUID id=UUID.randomUUID();when(customer.getId()).thenReturn(id);when(customers.findByOrganizationIdAndNationalId(org,"10000000146")).thenReturn(Optional.of(customer));
        var result=validator.validate(org,ImportType.CUSTOMER,customer("10000000146",""));
        assertThat(result.result()).isEqualTo(ImportRowResult.MATCHED_EXISTING);assertThat(result.matchedId()).isEqualTo(id);
        verify(customers).findByOrganizationIdAndNationalId(org,"10000000146");
    }
    @Test void nameAloneNeverAutoMergesAndFormulaTextIsRejected(){
        Customer existing=mock(Customer.class);when(existing.getId()).thenReturn(UUID.randomUUID());when(customers.findAllByOrganizationIdAndNameIgnoreCase(org,"Ali Veli")).thenReturn(List.of(existing));
        assertThat(validator.validate(org,ImportType.CUSTOMER,customer("","")).result()).isEqualTo(ImportRowResult.MATCHED_EXISTING).isNotEqualTo(ImportRowResult.VALID);
        Map<String,String> formula=customer("","");formula.put("name","=HYPERLINK(x)");assertThat(validator.validate(org,ImportType.CUSTOMER,formula).result()).isEqualTo(ImportRowResult.INVALID);
    }
    @Test void monetaryParsingAcceptsDocumentedSeparatorsButNotAmbiguousOrZeroOpening(){
        assertThat(ImportRowValidator.money("1234,56",false)).isEqualByComparingTo(new BigDecimal("1234.56"));
        assertThatThrownBy(()->ImportRowValidator.money("1.234,56",false)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(()->ImportRowValidator.money("0",false)).isInstanceOf(IllegalArgumentException.class);
    }
    @Test void previewUsesBulkNaturalKeyAndNameLookups(){
        when(customers.findAllByOrganizationIdAndNationalIdIn(eq(org),anyCollection())).thenReturn(List.of());
        when(customers.findAllByOrganizationIdAndUpperNameIn(eq(org),anyCollection())).thenReturn(List.of());
        var result=validator.validateAll(org,ImportType.CUSTOMER,List.of(customer("10000000146",""),customer("10000000146","")));
        assertThat(result).allMatch(x->x.result()==ImportRowResult.VALID);
        verify(customers,times(1)).findAllByOrganizationIdAndNationalIdIn(eq(org),anyCollection());
        verify(customers,times(1)).findAllByOrganizationIdAndUpperNameIn(eq(org),anyCollection());
        verify(customers,never()).findByOrganizationIdAndNationalId(any(),any());
    }
    @Test void invalidIdentifierChecksumsCannotBecomeMatchKeys(){
        assertThat(validator.validate(org,ImportType.CUSTOMER,customer("12345678901","")).result()).isEqualTo(ImportRowResult.INVALID);
        assertThat(ImportRowValidator.validVkn("1234567890")).isTrue();assertThat(ImportRowValidator.validVkn("1234567891")).isFalse();
    }
    @Test void invalidCustomerTypeIsActionableAndCannotBecomeAnImportCandidate(){
        Map<String,String> row=customer("","");row.put("type","PERSON");
        var result=validator.validate(org,ImportType.CUSTOMER,row);
        assertThat(result.result()).isEqualTo(ImportRowResult.INVALID);
        assertThat(result.decision()).isNull();assertThat(result.matchedId()).isNull();
        assertThat(result.message()).contains("type", "PERSON", "geçersiz", "Bireysel", "INDIVIDUAL", "şirket", "COMPANY")
                .doesNotContain("No enum constant", "com.halerp", "CustomerType");
        verifyNoInteractions(customers,producers,products,branches);
    }
    @Test void producerTypeUsesTheSameSafeBoundaryAndValidCompanyRemainsAccepted(){
        Map<String,String> row=customer("","");row.put("type","PERSON");
        assertThat(validator.validate(org,ImportType.PRODUCER,row).message()).contains("type alanındaki 'PERSON' değeri geçersiz").doesNotContain("ProducerType");
        row.put("type","COMPANY");
        assertThat(validator.validate(org,ImportType.CUSTOMER,row).result()).isEqualTo(ImportRowResult.VALID);
    }
    private static Map<String,String> customer(String national,String tax){Map<String,String>d=new HashMap<>();d.put("type","INDIVIDUAL");d.put("name","Ali Veli");d.put("national_id",national);d.put("tax_number",tax);return d;}
}
