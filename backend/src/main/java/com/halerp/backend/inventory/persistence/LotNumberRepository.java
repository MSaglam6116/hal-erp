package com.halerp.backend.inventory.persistence;

import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Repository;

@Repository
public class LotNumberRepository {
    private final EntityManager entityManager;

    public LotNumberRepository(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    public long nextValue() {
        Number value = (Number) entityManager
                .createNativeQuery("SELECT nextval('lot_number_sequence')")
                .getSingleResult();
        return value.longValue();
    }
}
