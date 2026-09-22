package com.halerp.backend.hks.application;

/** Deliberately generic so cross-tenant identifiers cannot be enumerated through response differences. */
public class HksResourceNotFoundException extends RuntimeException {
    public HksResourceNotFoundException() { super("HKS resource not found"); }
}
