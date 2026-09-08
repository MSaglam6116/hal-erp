package com.halerp.backend.customer.api.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateCustomerRequest(
        @NotBlank @Size(max = 200) String name,
        @Size(max = 100) String taxOffice,
        @Size(max = 30) String phone,
        @Email @Size(max = 150) String email,
        @Size(max = 100) String city,
        @Size(max = 100) String district,
        @Size(max = 500) String address
) implements com.halerp.backend.businessnumber.api.ServerNumberedRequest {}
