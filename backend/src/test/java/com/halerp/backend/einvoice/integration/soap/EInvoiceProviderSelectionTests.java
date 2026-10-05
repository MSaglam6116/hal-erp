package com.halerp.backend.einvoice.integration.soap;

import com.halerp.backend.einvoice.application.MockEInvoiceAccountSeeder;
import com.halerp.backend.einvoice.application.SaleInvoicePreviewService;
import com.halerp.backend.einvoice.application.port.EInvoiceProviderPort;
import com.halerp.backend.einvoice.integration.mock.MockEInvoiceAdapter;
import com.halerp.backend.einvoice.integration.security.EInvoiceCredentialVault;
import com.halerp.backend.einvoice.persistence.EInvoiceAccountRepository;
import com.halerp.backend.einvoice.persistence.EInvoiceSubmissionRepository;
import com.halerp.backend.product.persistence.ProductRepository;
import com.halerp.backend.commercial.persistence.SaleChargeRepository;
import com.halerp.backend.sale.persistence.SaleItemRepository;
import com.halerp.backend.sale.persistence.SaleRepository;
import com.halerp.backend.shared.security.CurrentUser;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class EInvoiceProviderSelectionTests {
    private ApplicationContextRunner context() {
        return new ApplicationContextRunner()
                .withUserConfiguration(IzibizEInvoiceAdapter.class, MockEInvoiceAdapter.class,
                        MockEInvoiceAccountSeeder.class, SaleInvoicePreviewService.class)
                .withBean(IzibizSoapClient.class, () -> mock(IzibizSoapClient.class))
                .withBean(IzibizSessionCache.class, () -> new IzibizSessionCache(new IzibizTransportProperties()))
                .withBean(EInvoiceAccountRepository.class, () -> mock(EInvoiceAccountRepository.class))
                .withBean(com.halerp.backend.organization.persistence.OrganizationRepository.class,
                        () -> mock(com.halerp.backend.organization.persistence.OrganizationRepository.class))
                .withBean(EInvoiceCredentialVault.class, () -> mock(EInvoiceCredentialVault.class))
                .withBean(SaleRepository.class, () -> mock(SaleRepository.class))
                .withBean(SaleItemRepository.class, () -> mock(SaleItemRepository.class))
                .withBean(SaleChargeRepository.class, () -> mock(SaleChargeRepository.class))
                .withBean(ProductRepository.class, () -> mock(ProductRepository.class))
                .withBean(EInvoiceSubmissionRepository.class, () -> mock(EInvoiceSubmissionRepository.class))
                .withBean(CurrentUser.class, () -> mock(CurrentUser.class));
    }

    @Test void missingProviderSettingRetainsTheRealFailClosedBoundaryWithoutDemoSeeding() {
        context().run(context -> {
            assertThat(context).hasSingleBean(EInvoiceProviderPort.class).hasSingleBean(IzibizEInvoiceAdapter.class)
                    .doesNotHaveBean(MockEInvoiceAdapter.class).doesNotHaveBean(MockEInvoiceAccountSeeder.class);
            assertThat(ReflectionTestUtils.getField(context.getBean(SaleInvoicePreviewService.class), "providerMode"))
                    .isEqualTo("izibiz");
            assertThat(new IzibizTransportProperties().isEnabled()).isFalse();
        });
    }

    @Test void mockRequiresExplicitSelectionAndHasOnePortAndAnHonestPreviewMode() {
        context().withPropertyValues("halerp.einvoice.provider=mock").run(context -> {
            assertThat(context).hasSingleBean(EInvoiceProviderPort.class).hasSingleBean(MockEInvoiceAdapter.class)
                    .hasSingleBean(MockEInvoiceAccountSeeder.class).doesNotHaveBean(IzibizEInvoiceAdapter.class);
            assertThat(ReflectionTestUtils.getField(context.getBean(SaleInvoicePreviewService.class), "providerMode"))
                    .isEqualTo("mock");
        });
    }

    @Test void explicitIzibizDoesNotSelectTheDemoProviderOrSeeder() {
        context().withPropertyValues("halerp.einvoice.provider=izibiz").run(context -> {
            assertThat(context).hasSingleBean(EInvoiceProviderPort.class).hasSingleBean(IzibizEInvoiceAdapter.class)
                    .doesNotHaveBean(MockEInvoiceAdapter.class).doesNotHaveBean(MockEInvoiceAccountSeeder.class);
        });
    }

    @Test void unknownProviderDoesNotSilentlyFallbackToMock() {
        context().withPropertyValues("halerp.einvoice.provider=unsupported").run(context -> {
            assertThat(context).doesNotHaveBean(EInvoiceProviderPort.class).doesNotHaveBean(MockEInvoiceAccountSeeder.class);
        });
    }
}
