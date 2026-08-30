package com.halerp.backend.operational.api.dto;
import java.util.List;
public record ReminderPageResponse(List<ReminderResponse> content,int number,int size,long totalElements,int totalPages,boolean first,boolean last) {}
