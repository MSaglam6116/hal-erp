package com.halerp.backend.operational.api.dto;
import java.util.List;
public record OperationalNotificationPageResponse(List<OperationalNotificationResponse> content,int number,int size,long totalElements,int totalPages,boolean first,boolean last) {}
