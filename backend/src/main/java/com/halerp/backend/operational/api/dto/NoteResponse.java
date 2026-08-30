package com.halerp.backend.operational.api.dto;
import com.halerp.backend.operational.domain.OperationalEntityType;
import java.time.Instant; import java.util.UUID;
public record NoteResponse(UUID id,OperationalEntityType entityType,UUID entityId,String title,String content,UUID authorId,String authorName,Instant createdAt,Instant updatedAt,Instant archivedAt,boolean editable) {}
