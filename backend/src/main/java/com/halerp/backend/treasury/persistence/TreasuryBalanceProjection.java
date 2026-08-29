package com.halerp.backend.treasury.persistence;
import java.math.BigDecimal; import java.util.UUID;
public interface TreasuryBalanceProjection { UUID getAccountId(); BigDecimal getBalance(); boolean getHasMovements(); }
