package com.halerp.backend.organization.api.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateCompanyRequest(
        @NotBlank @Size(max = 150) String name,
        @Size(max = 200) String legalName,
        @Size(max = 20) String taxNumber,
        @Size(max = 100) String taxOffice,
        @Size(max = 30) String phone,
        @Email @Size(max = 150) String email
) {
}
