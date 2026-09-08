package com.halerp.backend.customer.api.dto;

import com.halerp.backend.customer.domain.CustomerType;
import jakarta.validation.constraints.*;

public record CreateCustomerRequest(
        @NotNull CustomerType customerType,
        @NotBlank @Size(max = 200) String name,
        @Size(max = 11) String nationalId,
        @Size(max = 20) String taxNumber,
        @Size(max = 100) String taxOffice,
        @Size(max = 30) String phone,
        @Email @Size(max = 150) String email,
        @Size(max = 100) String city,
        @Size(max = 100) String district,
        @Size(max = 500) String address
) implements com.halerp.backend.businessnumber.api.ServerNumberedRequest {}
