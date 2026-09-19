package com.halerp.backend.platform.api.dto;

import com.halerp.backend.shared.validation.*;

import jakarta.validation.constraints.*;

import java.time.Instant;
import java.util.UUID;

public record PlatformProvisioningRequest(
        @NotBlank @Size(max = 50) String organizationCode,
        @NotBlank @Size(max = 150) @SafeText String organizationName,
        @NotBlank @Size(max = 150) @SafeText String companyName,
        @Size(max = 200) @SafeText String companyLegalName,
        @Size(max = 20) @ValidTaxNumber String companyTaxNumber,
        @Size(max = 100) @SafeText String companyTaxOffice,
        @Size(max = 30) @ValidPhone String companyPhone,
        @ValidEmail @Size(max = 150) String companyEmail,
        @NotBlank @Size(max = 50) String branchCode,
        @NotBlank @Size(max = 150) @SafeText String branchName,
        @NotBlank @Size(max = 100) @SafeText String branchCity,
        @Size(max = 100) @SafeText String branchDistrict,
        @Size(max = 500) @SafeText String branchAddress,
        @Size(max = 30) @ValidPhone String branchPhone,
        @NotBlank @Size(max = 100) String adminUsername,
        @ValidEmail @Size(max = 150) String adminEmail,
        @NotBlank @Size(min = 8, max = 64) String adminPassword,
        @NotBlank @Size(max = 100) @SafeText String adminFirstName,
        @NotBlank @Size(max = 100) @SafeText String adminLastName,
        @NotNull UUID subscriptionProductId,
        @NotNull Instant subscriptionStartsAt
) {}
