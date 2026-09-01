package com.halerp.backend.treasury.application; import java.util.UUID;
public class TreasuryNotFoundException extends RuntimeException { public TreasuryNotFoundException(UUID id){super("Kasa / hesap bulunamadı.");} }
