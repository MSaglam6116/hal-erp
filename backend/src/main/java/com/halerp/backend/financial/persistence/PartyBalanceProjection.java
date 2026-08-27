package com.halerp.backend.financial.persistence;

import java.math.BigDecimal;
import java.util.UUID;

public interface PartyBalanceProjection {
    UUID getPartyId();
    BigDecimal getBalance();
}
