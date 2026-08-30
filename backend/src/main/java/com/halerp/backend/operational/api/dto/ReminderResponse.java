package com.halerp.backend.operational.api.dto;
import com.halerp.backend.operational.domain.*;
import java.time.Instant; import java.util.UUID;
public record ReminderResponse(UUID id,String title,String description,Instant dueAt,ReminderPriority priority,ReminderStatus status,
 OperationalEntityType entityType,UUID entityId,UUID branchId,UUID createdByUserId,String createdByName,UUID assignedToUserId,String assignedToName,
 Instant createdAt,Instant updatedAt,Instant completedAt,Instant cancelledAt,boolean overdue,boolean dueToday,boolean editable) {}
