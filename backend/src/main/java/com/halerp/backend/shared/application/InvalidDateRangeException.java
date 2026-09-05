package com.halerp.backend.shared.application;

public class InvalidDateRangeException extends IllegalArgumentException {
    public InvalidDateRangeException() {
        super("Başlangıç tarihi bitiş tarihinden sonra olamaz.");
    }
}
