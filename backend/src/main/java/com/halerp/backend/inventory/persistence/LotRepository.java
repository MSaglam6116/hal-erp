package com.halerp.backend.inventory.persistence;

import com.halerp.backend.inventory.domain.Lot;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface LotRepository extends JpaRepository<Lot, UUID> {}
