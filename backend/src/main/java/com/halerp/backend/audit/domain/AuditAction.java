package com.halerp.backend.audit.domain;

public enum AuditAction {
    CREATE, UPDATE, COMPLETE, CANCEL, REVERSE, ACTIVATE, DEACTIVATE,
    ACCESS_UPDATE, PASSWORD_RESET, PASSWORD_CHANGE
}
