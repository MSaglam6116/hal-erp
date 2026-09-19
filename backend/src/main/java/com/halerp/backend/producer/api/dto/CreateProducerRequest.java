package com.halerp.backend.producer.api.dto;

import com.halerp.backend.shared.validation.*;

import com.halerp.backend.producer.domain.ProducerType;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateProducerRequest(
        @NotNull ProducerType producerType,
        @NotBlank @Size(max = 200) @SafeText String name,
        @Size(max = 11) @ValidTcKn String nationalId,
        @Size(max = 20) @ValidTaxNumber String taxNumber,
        @Size(max = 100) @SafeText String taxOffice,
        @Size(max = 30) @ValidPhone String phone,
        @ValidEmail @Size(max = 150) String email,
        @Size(max = 100) @SafeText String city,
        @Size(max = 100) @SafeText String district,
        @Size(max = 500) @SafeText String address
) implements com.halerp.backend.businessnumber.api.ServerNumberedRequest {}
