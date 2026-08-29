package com.halerp.backend.treasury.application; import java.util.UUID;
public class TreasuryNotFoundException extends RuntimeException { public TreasuryNotFoundException(UUID id){super("Treasury account not found: "+id);} }
