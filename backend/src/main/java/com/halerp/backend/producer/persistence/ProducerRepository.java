package com.halerp.backend.producer.persistence;

import com.halerp.backend.producer.domain.Producer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.Collection;
import org.springframework.data.domain.Pageable;

public interface ProducerRepository extends JpaRepository<Producer, UUID> {
    List<Producer> findAllByOrganizationIdOrderByNameAsc(UUID organizationId);
    Optional<Producer> findByOrganizationIdAndNationalId(UUID organizationId, String nationalId);
    Optional<Producer> findByOrganizationIdAndTaxNumber(UUID organizationId, String taxNumber);
    List<Producer> findAllByOrganizationIdAndNationalIdIn(UUID organizationId, Collection<String> nationalIds);
    List<Producer> findAllByOrganizationIdAndTaxNumberIn(UUID organizationId, Collection<String> taxNumbers);
    List<Producer> findAllByOrganizationIdAndNameIgnoreCase(UUID organizationId, String name);
    @Query("select producer from Producer producer where producer.organization.id=:organizationId and upper(producer.name) in :names")
    List<Producer> findAllByOrganizationIdAndUpperNameIn(@Param("organizationId") UUID organizationId,@Param("names") Collection<String> names);
    @Query("""
            select producer from Producer producer
            where producer.organization.id=:organizationId
              and (:active is null or producer.active=:active)
              and (:query='' or lower(producer.name) like lower(concat('%',:query,'%'))
                   or lower(producer.businessNumber) like lower(concat('%',:query,'%'))
                   or coalesce(producer.nationalId,'') like concat('%',:query,'%')
                   or coalesce(producer.taxNumber,'') like concat('%',:query,'%')
                   or coalesce(producer.phone,'') like concat('%',:query,'%'))
            order by producer.name asc, producer.id asc
            """)
    List<Producer> searchForSelection(@Param("organizationId") UUID organizationId,
                                      @Param("query") String query,
                                      @Param("active") Boolean active,
                                      Pageable pageable);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select producer from Producer producer where producer.id = :id")
    Optional<Producer> findByIdForUpdate(@Param("id") UUID id);
}
