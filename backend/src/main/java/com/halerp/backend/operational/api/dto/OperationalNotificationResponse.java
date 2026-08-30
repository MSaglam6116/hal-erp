package com.halerp.backend.operational.api.dto;
import com.halerp.backend.operational.domain.*; import java.time.Instant; import java.util.UUID;
public record OperationalNotificationResponse(OperationalNotificationCategory category,NotificationSeverity severity,String title,String message,String sourceType,UUID sourceId,Instant occurredAt) {}
