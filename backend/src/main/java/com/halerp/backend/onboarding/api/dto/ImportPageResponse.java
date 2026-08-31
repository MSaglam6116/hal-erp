package com.halerp.backend.onboarding.api.dto;

import java.util.List;

public record ImportPageResponse<T>(List<T> content, int page, int size, long totalElements,
                                    int totalPages, boolean first, boolean last) {}
