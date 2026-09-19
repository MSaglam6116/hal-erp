package com.halerp.backend.sale;

import com.halerp.backend.sale.persistence.SaleRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Transactional
class SaleLastPriceQueryTests {
    @Autowired private SaleRepository sales;

    @Test
    void lastPriceQueryIsValidSqlAndScopedToAnUnknownCustomer() {
        assertTrue(sales.findLastPrices(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                List.of(UUID.randomUUID(), UUID.randomUUID())).isEmpty());
    }
}
