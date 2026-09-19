package com.halerp.backend.operational.api.dto;

import com.halerp.backend.shared.validation.*;
import com.halerp.backend.operational.domain.*;
import jakarta.validation.constraints.*;
import java.time.Instant; import java.util.UUID;
public record ReminderRequest(@NotBlank @Size(max=150) @SafeText String title,@Size(max=2000) @SafeText String description,@NotNull Instant dueAt,
 @NotNull ReminderPriority priority,UUID assignedToUserId,OperationalEntityType entityType,UUID entityId) {}
