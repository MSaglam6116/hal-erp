package com.halerp.backend.operational.persistence;
import java.time.Instant; import java.util.UUID;
public interface OperationalNotificationProjection {String getCategory();String getSeverity();String getTitle();String getMessage();String getSourceType();UUID getSourceId();Instant getOccurredAt();}
