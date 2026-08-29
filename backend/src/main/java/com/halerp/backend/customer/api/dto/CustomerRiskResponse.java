package com.halerp.backend.customer.api.dto;
import com.halerp.backend.customer.domain.CustomerRiskStatus;
import java.time.*;
import java.util.UUID;
public record CustomerRiskResponse(CustomerRiskStatus configuredStatus,CustomerRiskStatus effectiveStatus,String reason,LocalDate validFrom,LocalDate validTo,boolean expired,UUID updatedByUserId,String updatedByUsername,Instant updatedAt){}
