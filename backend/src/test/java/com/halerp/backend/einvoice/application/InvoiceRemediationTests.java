package com.halerp.backend.einvoice.application;

import com.halerp.backend.einvoice.application.port.*;
import com.halerp.backend.einvoice.domain.*;
import com.halerp.backend.einvoice.integration.mock.MockEInvoiceAdapter;
import com.halerp.backend.einvoice.integration.security.*;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.shared.security.CurrentUser;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import java.time.Instant;
import java.util.UUID;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class InvoiceRemediationTests {
    final Organization org=mock(Organization.class);
    final CurrentUser current=mock(CurrentUser.class);
    final EInvoiceCredentialVault vault=mock(EInvoiceCredentialVault.class);
    InvoiceRemediationTests(){UUID id=UUID.randomUUID();when(org.getId()).thenReturn(id);when(current.organizationId()).thenReturn(id);when(current.organization()).thenReturn(org);when(vault.open(any())).thenReturn(new EInvoiceCredentials("synthetic","synthetic"));}
    EInvoiceAccount account(String profile){var a=new EInvoiceAccount(org,"Synthetic",profile,"1111111111","urn:mail:synthetic",new EncryptedEInvoiceCredentials(new byte[17],new byte[12],(short)1,1),Instant.now());ReflectionTestUtils.setField(a,"id",UUID.randomUUID());a.setEnabled(true);return a;}
    @Test void mockRealMockSwitchPreservesOnlyCompatibleProviderEvidence() {
        var mockProvider=spy(new MockEInvoiceAdapter());var real=mock(EInvoiceProviderPort.class);
        when(real.checkUser(any(),eq("2222222222"))).thenReturn(new EInvoiceProviderPort.TaxpayerLookup(true,"urn:mail:real-double","Synthetic"));
        var mockService=new EInvoiceTaxpayerService(vault,mockProvider,current);
        var realService=new EInvoiceTaxpayerService(vault,real,current);
        var demo=account("DEMO");var live=account("test");
        var evidence=mockService.check(demo,"2222222222");assertThat(evidence.getGibAlias()).contains("mock-");
        assertThat(realService.check(live,"2222222222").getGibAlias()).isEqualTo("urn:mail:real-double");
        assertThat(mockService.check(demo,"2222222222")).isSameAs(evidence);
        verify(real,times(1)).checkUser(any(),any());verify(mockProvider,times(1)).checkUser(any(),any());
        assertThatThrownBy(()->realService.check(demo,"2222222222")).isInstanceOf(EInvoiceInvalidRequestException.class);
        assertThatThrownBy(()->mockService.check(live,"2222222222")).isInstanceOf(EInvoiceInvalidRequestException.class);
    }
    @Test void credentialRotationAccountAndEnvironmentChangesCannotReuseRegistryEvidence() {
        var real=mock(EInvoiceProviderPort.class);when(real.checkUser(any(),any())).thenReturn(new EInvoiceProviderPort.TaxpayerLookup(false,null,null));
        var service=new EInvoiceTaxpayerService(vault,real,current);var a=account("test");service.check(a,"2222222222");service.check(a,"2222222222");
        a.rotateCredentials(new EncryptedEInvoiceCredentials(new byte[17],new byte[12],(short)1,1),Instant.now());service.check(a,"2222222222");
        a.updateMetadata("Synthetic","production","1111111111","urn:mail:synthetic");service.check(a,"2222222222");
        service.check(account("production"),"2222222222");verify(real,times(4)).checkUser(any(),any());
    }
    @Test void wrongOrganizationAndDisabledAccountsAreRejectedBeforeLookup() {
        var real=mock(EInvoiceProviderPort.class);var service=new EInvoiceTaxpayerService(vault,real,current);var a=account("test");
        a.setEnabled(false);assertThatThrownBy(()->service.check(a,"2222222222")).isInstanceOf(EInvoiceResourceNotFoundException.class);
        a.setEnabled(true);when(current.organizationId()).thenReturn(UUID.randomUUID());assertThatThrownBy(()->service.check(a,"2222222222")).isInstanceOf(EInvoiceResourceNotFoundException.class);
        verifyNoInteractions(real);
    }
    @Test void seededMockAccountCannotBeRelabelledIntoRealProviderProvenance() {
        var a=account("DEMO");assertThatThrownBy(()->a.updateMetadata("Live","test","1111111111","urn:mail:live")).isInstanceOf(IllegalArgumentException.class);
        assertThat(a.getEnvironmentProfile()).isEqualTo("DEMO");
    }
    @Test void incompatibleMockAccountCannotReachRealProviderConnectionOrCredentialLookup() {
        var repository=mock(com.halerp.backend.einvoice.persistence.EInvoiceAccountRepository.class);
        var writer=mock(EInvoiceHealthStateWriter.class);var real=mock(EInvoiceProviderPort.class);
        var demo=account("DEMO");when(repository.findByIdAndOrganizationId(demo.getId(),org.getId())).thenReturn(java.util.Optional.of(demo));
        var connection=new EInvoiceConnectionTestService(repository,vault,real,writer,current);
        clearInvocations(vault);
        assertThatThrownBy(()->connection.check(demo.getId())).isInstanceOf(EInvoiceInvalidRequestException.class);
        verifyNoInteractions(real,vault,writer);
    }
    @Test void realDocumentSnapshotReadsAuthoritativeUblFinancialValues() {
        UUID sale=UUID.randomUUID();String uuid=UUID.randomUUID().toString();
        var context=EInvoiceTestDocumentFactory.preview(sale,EInvoiceDocumentType.EFATURA,"EFT2026000000001",uuid);
        byte[] content=EInvoiceTestDocumentFactory.invoice(context.invoiceNumber(),uuid,"TEMELFATURA","1111111111","2222222222",null);
        var document=EInvoicePreviewDocumentReader.read(content,context);
        assertThat(document.totals().payableAmount()).isEqualByComparingTo("120.00");assertThat(document.lines().getFirst().vatRate()).isEqualByComparingTo("20.00");
        assertThat(document.issueTime()).isEqualTo(java.time.LocalTime.of(1,30));assertThat(document.amountInWords()).isEqualTo(TurkishMoneyWords.toWords(new java.math.BigDecimal("120.00")));
        assertThat(document.mockProvider()).isFalse();
        assertThatThrownBy(()->document.lines().clear()).isInstanceOf(UnsupportedOperationException.class);
    }
    @Test void inconsistentOrIncompleteRealFinancialContentFailsBeforeIssuance() {
        UUID sale=UUID.randomUUID();String uuid=UUID.randomUUID().toString();var context=EInvoiceTestDocumentFactory.preview(sale,EInvoiceDocumentType.EFATURA,"EFT2026000000001",uuid);
        String content=new String(EInvoiceTestDocumentFactory.invoice(context.invoiceNumber(),uuid,"TEMELFATURA","1111111111","2222222222",null),java.nio.charset.StandardCharsets.UTF_8);
        assertThatThrownBy(()->EInvoicePreviewDocumentReader.read(content.replace("120.00","119.99").getBytes(java.nio.charset.StandardCharsets.UTF_8),context)).isInstanceOf(EInvoiceInvalidRequestException.class);
        assertThatThrownBy(()->EInvoicePreviewDocumentReader.read("<Invoice/>".getBytes(java.nio.charset.StandardCharsets.UTF_8),context)).isInstanceOf(EInvoiceInvalidRequestException.class);
        String conflicting=content.replace("<cac:TaxSubtotal>","<cac:TaxSubtotal><cbc:Percent>1.00</cbc:Percent>");
        assertThatThrownBy(()->EInvoicePreviewDocumentReader.read(conflicting.getBytes(java.nio.charset.StandardCharsets.UTF_8),context)).isInstanceOf(EInvoiceInvalidRequestException.class);
    }
}
