package com.halerp.backend.platform.api.dto;

import jakarta.validation.constraints.*;

import java.time.Instant;

public record PlatformProvisioningRequest(
        @NotBlank @Size(max = 50) String organizationCode,
        @NotBlank @Size(max = 150) String organizationName,
        @NotBlank @Size(max = 150) String companyName,
        @Size(max = 200) String companyLegalName,
        @Size(max = 20) String companyTaxNumber,
        @Size(max = 100) String companyTaxOffice,
        @Size(max = 30) String companyPhone,
        @Email @Size(max = 150) String companyEmail,
        @NotBlank @Size(max = 50) String branchCode,
        @NotBlank @Size(max = 150) String branchName,
        @NotBlank @Size(max = 100) String branchCity,
        @Size(max = 100) String branchDistrict,
        @Size(max = 500) String branchAddress,
        @Size(max = 30) String branchPhone,
        @NotBlank @Size(max = 100) String adminUsername,
        @Email @Size(max = 150) String adminEmail,
        @NotBlank @Size(min = 8, max = 64) String adminPassword,
        @NotBlank @Size(max = 100) String adminFirstName,
        @NotBlank @Size(max = 100) String adminLastName,
        @NotBlank @Size(max = 50) String subscriptionPlanCode,
        @NotNull Instant subscriptionStartsAt,
        @NotNull Instant subscriptionEndsAt
) {}
