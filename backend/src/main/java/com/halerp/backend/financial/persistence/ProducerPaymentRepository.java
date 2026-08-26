package com.halerp.backend.financial.persistence;

import com.halerp.backend.financial.domain.ProducerPayment;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.util.*;

public interface ProducerPaymentRepository extends JpaRepository<ProducerPayment, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select payment from ProducerPayment payment where payment.id = :id")
    Optional<ProducerPayment> findByIdForUpdate(@Param("id") UUID id);
}
