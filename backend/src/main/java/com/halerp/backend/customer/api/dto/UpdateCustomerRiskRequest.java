package com.halerp.backend.customer.api.dto;
import com.halerp.backend.customer.domain.CustomerRiskStatus;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
public record UpdateCustomerRiskRequest(@NotNull CustomerRiskStatus status,@Size(max=500) String reason,LocalDate validFrom,LocalDate validTo){}
