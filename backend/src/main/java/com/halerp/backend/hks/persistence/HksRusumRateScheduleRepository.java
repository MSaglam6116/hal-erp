package com.halerp.backend.hks.persistence;

import com.halerp.backend.hks.domain.HksRusumRateSchedule;
import com.halerp.backend.hks.domain.HksRusumSaleLocation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface HksRusumRateScheduleRepository extends JpaRepository<HksRusumRateSchedule, UUID> {
    /** The single rate effective for this sale location on the given date, if any (global, not tenant-scoped). */
    @Query("select r from HksRusumRateSchedule r where r.saleLocation=:saleLocation and r.effectiveFrom<=:asOf "
            + "and (r.effectiveTo is null or r.effectiveTo>=:asOf) order by r.effectiveFrom desc")
    List<HksRusumRateSchedule> findEffective(@Param("saleLocation") HksRusumSaleLocation saleLocation, @Param("asOf") LocalDate asOf);

    default Optional<HksRusumRateSchedule> findEffectiveOn(HksRusumSaleLocation saleLocation, LocalDate asOf) {
        List<HksRusumRateSchedule> matches = findEffective(saleLocation, asOf);
        return matches.isEmpty() ? Optional.empty() : Optional.of(matches.get(0));
    }
}
