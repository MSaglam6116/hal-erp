package com.halerp.backend.platform.api.dto;
import java.util.*;

public record PlatformOrganizationDetailResponse(PlatformOrganizationResponse organization,
        List<CompanySummary> companies, List<BranchSummary> branches, long activeAdministrators) {
    public record CompanySummary(UUID id, String name, String legalName, boolean active) {}
    public record BranchSummary(UUID id, UUID companyId, String code, String name, String city, boolean active) {}
}
