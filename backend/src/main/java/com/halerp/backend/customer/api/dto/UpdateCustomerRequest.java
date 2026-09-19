package com.halerp.backend.customer.api.dto;

import com.halerp.backend.shared.validation.*;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateCustomerRequest(
        @NotBlank @Size(max = 200) @SafeText String name,
        @Size(max = 100) @SafeText String taxOffice,
        @Size(max = 30) @ValidPhone String phone,
        @ValidEmail @Size(max = 150) String email,
        @Size(max = 100) @SafeText String city,
        @Size(max = 100) @SafeText String district,
        @Size(max = 500) @SafeText String address
) implements com.halerp.backend.businessnumber.api.ServerNumberedRequest {}
