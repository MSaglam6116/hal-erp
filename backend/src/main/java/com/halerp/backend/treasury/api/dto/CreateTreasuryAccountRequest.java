package com.halerp.backend.treasury.api.dto;

import com.halerp.backend.shared.validation.*;
import com.halerp.backend.treasury.domain.TreasuryAccountType; import jakarta.validation.constraints.*; import java.util.UUID;
public record CreateTreasuryAccountRequest(@NotBlank @Size(max=50) String code,@NotBlank @Size(max=150) @SafeText String name,@NotNull TreasuryAccountType accountType,UUID branchId) {}
