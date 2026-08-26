package com.halerp.backend.commercial.persistence;

import com.halerp.backend.commercial.domain.GoodsReceiptCharge;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface GoodsReceiptChargeRepository extends JpaRepository<GoodsReceiptCharge, UUID> {}
