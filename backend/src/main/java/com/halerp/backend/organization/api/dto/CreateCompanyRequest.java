package com.halerp.backend.organization.api.dto;

import com.halerp.backend.shared.validation.*;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateCompanyRequest(
        @NotBlank @Size(max = 150) @SafeText String name,
        @Size(max = 200) @SafeText String legalName,
        @Size(max = 20) @ValidTaxNumber String taxNumber,
        @Size(max = 100) @SafeText String taxOffice,
        @Size(max = 30) @ValidPhone String phone,
        @ValidEmail @Size(max = 150) String email
) {
}
