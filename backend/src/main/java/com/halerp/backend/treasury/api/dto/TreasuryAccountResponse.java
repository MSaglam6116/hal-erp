package com.halerp.backend.treasury.api.dto;
import com.halerp.backend.treasury.domain.TreasuryAccountType; import java.math.BigDecimal; import java.time.Instant; import java.util.UUID;
public record TreasuryAccountResponse(UUID id,UUID branchId,String branchCode,String branchName,String code,String name,
        TreasuryAccountType accountType,boolean active,BigDecimal currentBalance,boolean openingBalanceAllowed,
        Instant createdAt,Instant updatedAt) {}
