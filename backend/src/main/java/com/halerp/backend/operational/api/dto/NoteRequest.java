package com.halerp.backend.operational.api.dto;
import com.halerp.backend.operational.domain.OperationalEntityType;
import jakarta.validation.constraints.*;
import java.util.UUID;
public record NoteRequest(@NotNull OperationalEntityType entityType,@NotNull UUID entityId,@Size(max=150) String title,@NotBlank @Size(max=2000) String content) {}
