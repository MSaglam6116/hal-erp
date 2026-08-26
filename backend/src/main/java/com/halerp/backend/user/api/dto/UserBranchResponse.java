package com.halerp.backend.user.api.dto;

import java.util.UUID;

public record UserBranchResponse(UUID id, String code, String name) {}
