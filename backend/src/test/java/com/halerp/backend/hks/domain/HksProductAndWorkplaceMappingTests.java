package com.halerp.backend.hks.domain;

import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.product.domain.*;
import com.halerp.backend.user.domain.AppUser;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class HksProductAndWorkplaceMappingTests {
    @Test void productMappingRequiresSameTenantAndExplicitApproval() {
        UUID organizationId = UUID.randomUUID();
        Organization organization = organization(organizationId);
        HksAccount account = mock(HksAccount.class);
        when(account.getOrganization()).thenReturn(organization);
        OfficialProduct product = mock(OfficialProduct.class);
        when(product.getId()).thenReturn(UUID.randomUUID());
        HksProductMapping mapping = new HksProductMapping(organization, account, "0007", null, null, product, null);
        assertThat(mapping.getHksProductId()).isEqualTo("0007");
        assertThat(mapping.getStatus()).isEqualTo(HksProductMappingStatus.PENDING_APPROVAL);
        AppUser actor = mock(AppUser.class);
        mapping.approve(actor, Instant.now());
        assertThat(mapping.getStatus()).isEqualTo(HksProductMappingStatus.APPROVED);

        Organization other = organization(UUID.randomUUID());
        assertThatThrownBy(() -> new HksProductMapping(other, account, "7", null, null, product, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test void productMappingRejectsVariantFromAnotherOfficialProduct() {
        Organization organization = organization(UUID.randomUUID());
        HksAccount account = mock(HksAccount.class); when(account.getOrganization()).thenReturn(organization);
        OfficialProduct target = mock(OfficialProduct.class); when(target.getId()).thenReturn(UUID.randomUUID());
        OfficialProduct other = mock(OfficialProduct.class); when(other.getId()).thenReturn(UUID.randomUUID());
        OfficialProductVariant variant = mock(OfficialProductVariant.class); when(variant.getProduct()).thenReturn(other);
        assertThatThrownBy(() -> new HksProductMapping(organization, account, "7", "8", null, target, variant))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test void remoteWorkplaceObservationNeverChangesLocalAdministratorApproval() {
        // Constructor tenant invariants are covered by Phase 1; use a mock to focus the independent statuses.
        HksWorkplaceMapping mapping = mock(HksWorkplaceMapping.class, CALLS_REAL_METHODS);
        org.springframework.test.util.ReflectionTestUtils.setField(mapping, "displayNameSnapshot", "Eski Ad");
        org.springframework.test.util.ReflectionTestUtils.setField(mapping, "verificationStatus", HksWorkplaceVerificationStatus.APPROVED);
        mapping.recordRemoteVerification(true, "Yeni Ad", Instant.now());
        assertThat(mapping.getRemoteVerificationStatus()).isEqualTo(HksRemoteVerificationStatus.CHANGED);
        assertThat(mapping.getVerificationStatus()).isEqualTo(HksWorkplaceVerificationStatus.APPROVED);
    }

    private static Organization organization(UUID id) {
        Organization value = mock(Organization.class); when(value.getId()).thenReturn(id); return value;
    }
}
