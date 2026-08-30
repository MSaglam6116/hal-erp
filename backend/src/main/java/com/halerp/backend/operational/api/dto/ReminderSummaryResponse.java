package com.halerp.backend.operational.api.dto;
import java.util.List;
public record ReminderSummaryResponse(long overdue,long dueToday,long upcoming,List<ReminderResponse> next) {}
